package com.raftime.endlessocean.net;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.ShipControl;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

public final class Net {
    private Net() {}
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String n) { return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, n)); }

    /** The sea, the ship's identity and the few ship values the renderers need. */
    public record Sea(boolean active, WaveState s, UUID ship, BlockPos core, float rudder, float anchor, boolean anchorDown, float speed) implements CustomPacketPayload {
        public static final Type<Sea> TYPE = id("sea");
        public static final StreamCodec<FriendlyByteBuf, Sea> CODEC = StreamCodec.of(Sea::write, Sea::read);
        private static void write(FriendlyByteBuf b, Sea p) {
            b.writeBoolean(p.active); WaveState s = p.s;
            b.writeFloat((float) s.waveHeight); b.writeFloat((float) s.storm); b.writeFloat((float) s.currentX); b.writeFloat((float) s.currentZ); b.writeBoolean(s.rogueActive);
            if (s.rogueActive) for (double v : new double[]{s.rogueX, s.rogueZ, s.rogueDirX, s.rogueDirZ, s.rogueHeight, s.rogueStart}) b.writeDouble(v);
            b.writeBoolean(p.ship != null); if (p.ship != null) { b.writeUUID(p.ship); b.writeBlockPos(p.core); }
            b.writeFloat(p.rudder); b.writeFloat(p.anchor); b.writeBoolean(p.anchorDown); b.writeFloat(p.speed);
        }
        private static Sea read(FriendlyByteBuf b) {
            boolean a = b.readBoolean(); WaveState s = new WaveState();
            s.waveHeight = b.readFloat(); s.storm = b.readFloat(); s.currentX = b.readFloat(); s.currentZ = b.readFloat(); s.rogueActive = b.readBoolean();
            if (s.rogueActive) { s.rogueX = b.readDouble(); s.rogueZ = b.readDouble(); s.rogueDirX = b.readDouble(); s.rogueDirZ = b.readDouble(); s.rogueHeight = b.readDouble(); s.rogueStart = b.readDouble(); }
            UUID id = null; BlockPos c = BlockPos.ZERO; if (b.readBoolean()) { id = b.readUUID(); c = b.readBlockPos(); }
            return new Sea(a, s, id, c, b.readFloat(), b.readFloat(), b.readBoolean(), b.readFloat());
        }
        @Override public Type<Sea> type() { return TYPE; }
    }

    /** Who is operating what. Sent to everyone, so each crew member sees the others at work. */
    public record StationState(UUID who, BlockPos pos, boolean on) implements CustomPacketPayload {
        public static final Type<StationState> TYPE = id("station");
        public static final StreamCodec<ByteBuf, StationState> CODEC = StreamCodec.composite(net.minecraft.core.UUIDUtil.STREAM_CODEC, StationState::who, BlockPos.STREAM_CODEC, StationState::pos, ByteBufCodecs.BOOL, StationState::on, StationState::new);
        @Override public Type<StationState> type() { return TYPE; }
    }

    /** Player input while at a wheel or weapon. The server owns every consequence. */
    public record Input(boolean left, boolean right, boolean fire, boolean leave, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<Input> TYPE = id("input");
        public static final StreamCodec<ByteBuf, Input> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Input::left, ByteBufCodecs.BOOL, Input::right, ByteBufCodecs.BOOL, Input::fire, ByteBufCodecs.BOOL, Input::leave, ByteBufCodecs.FLOAT, Input::yaw, ByteBufCodecs.FLOAT, Input::pitch, Input::new);
        @Override public Type<Input> type() { return TYPE; }
    }

    public record AcceptReturn() implements CustomPacketPayload {
        public static final Type<AcceptReturn> TYPE = id("return");
        public static final StreamCodec<ByteBuf, AcceptReturn> CODEC = StreamCodec.unit(new AcceptReturn());
        @Override public Type<AcceptReturn> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("2");
        r.playToClient(Sea.TYPE, Sea.CODEC, (p, c) -> com.raftime.endlessocean.client.ClientState.receive(p));
        r.playToClient(StationState.TYPE, StationState.CODEC, (p, c) -> com.raftime.endlessocean.client.ClientState.receive(p));
        r.playToServer(Input.TYPE, Input.CODEC, Net::input);
        r.playToServer(AcceptReturn.TYPE, AcceptReturn.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) Adventure.acceptRescue(s); });
    }

    private static void input(Input p, IPayloadContext c) {
        if (!(c.player() instanceof ServerPlayer s)) return;
        if (p.leave) { ShipControl.leave(s); return; }
        ShipControl.Station st = ShipControl.station(s);
        if (st == null || !Float.isFinite(p.yaw) || !Float.isFinite(p.pitch)) return;
        st.left = p.left; st.right = p.right; st.fire |= p.fire; st.yaw = p.yaw; st.pitch = net.minecraft.util.Mth.clamp(p.pitch, -90, 90);
    }

    public static void sendStation(ServerPlayer p, BlockPos pos, boolean on) { PacketDistributor.sendToAllPlayers(new StationState(p.getUUID(), pos, on)); }

    private static Sea sea(ServerLevel l, AdventureData d) {
        return new Sea(true, Ocean.of(l).state.copy(), d.started ? d.shipId : null, d.corePos, (float) d.rudder, d.anchorProgress, d.anchorDown, (float) d.speed);
    }
    public static void syncSea(ServerLevel l, AdventureData d) {
        if (l.getGameTime() % 4 != 0) return;
        Sea p = sea(l, d);
        for (ServerPlayer s : l.players()) PacketDistributor.sendToPlayer(s, p);
    }
    public static void syncAll(ServerPlayer p) {
        ServerLevel l = p.server.overworld();
        if (Adventure.isPreset(l)) PacketDistributor.sendToPlayer(p, sea(l, AdventureData.get(p.server)));
        ShipControl.stations((who, pos) -> PacketDistributor.sendToPlayer(p, new StationState(who, pos, true)));
    }
}
