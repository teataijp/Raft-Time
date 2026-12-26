package com.raftime.endlessocean.net;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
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

    /** The state of the sea, or word that this level has none that moves. */
    public record Sea(boolean active, WaveState s) implements CustomPacketPayload {
        public static final Type<Sea> TYPE = id("sea");
        public static final StreamCodec<FriendlyByteBuf, Sea> CODEC = StreamCodec.of(Sea::write, Sea::read);
        private static void write(FriendlyByteBuf b, Sea p) {
            b.writeBoolean(p.active); WaveState s = p.s;
            b.writeFloat((float) s.waveHeight); b.writeFloat((float) s.storm); b.writeFloat((float) s.currentX); b.writeFloat((float) s.currentZ); b.writeBoolean(s.rogueActive);
            if (s.rogueActive) for (double v : new double[]{s.rogueX, s.rogueZ, s.rogueDirX, s.rogueDirZ, s.rogueHeight, s.rogueStart}) b.writeDouble(v);
        }
        private static Sea read(FriendlyByteBuf b) {
            boolean a = b.readBoolean(); WaveState s = new WaveState();
            s.waveHeight = b.readFloat(); s.storm = b.readFloat(); s.currentX = b.readFloat(); s.currentZ = b.readFloat(); s.rogueActive = b.readBoolean();
            if (s.rogueActive) { s.rogueX = b.readDouble(); s.rogueZ = b.readDouble(); s.rogueDirX = b.readDouble(); s.rogueDirZ = b.readDouble(); s.rogueHeight = b.readDouble(); s.rogueStart = b.readDouble(); }
            return new Sea(a, s);
        }
        @Override public Type<Sea> type() { return TYPE; }
    }

    /** Islands close by as x, z, radius: the sea is calm around them, and both sides have to agree where. */
    public record Chart(double[] isles) implements CustomPacketPayload {
        public static final Type<Chart> TYPE = id("chart");
        public static final StreamCodec<FriendlyByteBuf, Chart> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.isles.length); for (double v : p.isles) b.writeDouble(v); }, b -> { double[] v = new double[Math.min(3000, b.readVarInt())]; for (int i = 0; i < v.length; i++) v[i] = b.readDouble(); return new Chart(v); });
        @Override public Type<Chart> type() { return TYPE; }
    }

    /** What the renderers and sounds need to know about one ship. flood is the height of the water in its hold in its own blocks, or NaN. */
    public record Ship(UUID id, BlockPos core, int facing, float rudder, float anchor, boolean down, boolean holding, double ironX, double ironZ, float speed, float flood, long[] holes, boolean plated) {
        static void write(FriendlyByteBuf b, Ship s) { b.writeUUID(s.id); b.writeBlockPos(s.core); b.writeByte(s.facing); b.writeFloat(s.rudder); b.writeFloat(s.anchor); b.writeBoolean(s.down); b.writeBoolean(s.holding); b.writeDouble(s.ironX); b.writeDouble(s.ironZ); b.writeFloat(s.speed); b.writeFloat(s.flood); b.writeLongArray(s.holes); b.writeBoolean(s.plated); }
        static Ship read(FriendlyByteBuf b) { return new Ship(b.readUUID(), b.readBlockPos(), b.readByte(), b.readFloat(), b.readFloat(), b.readBoolean(), b.readBoolean(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readLongArray(), b.readBoolean()); }
    }
    /** Every ship in sight. Ships that are missing from it have gone. */
    public record InSight(java.util.List<Ship> ships) implements CustomPacketPayload {
        public static final Type<InSight> TYPE = id("ships");
        public static final StreamCodec<FriendlyByteBuf, InSight> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.ships.size()); for (Ship s : p.ships) Ship.write(b, s); }, b -> { int n = b.readVarInt(); java.util.List<Ship> l = new java.util.ArrayList<>(); for (int i = 0; i < n; i++) l.add(Ship.read(b)); return new InSight(l); });
        @Override public Type<InSight> type() { return TYPE; }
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

    /** Lightning has hit the sea, or the ship. Clients draw the bolt and play its thunder, late by its distance. */
    public record Strike(double x, double y, double z, boolean ship) implements CustomPacketPayload {
        public static final Type<Strike> TYPE = id("strike");
        public static final StreamCodec<ByteBuf, Strike> CODEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, Strike::x, ByteBufCodecs.DOUBLE, Strike::y, ByteBufCodecs.DOUBLE, Strike::z, ByteBufCodecs.BOOL, Strike::ship, Strike::new);
        @Override public Type<Strike> type() { return TYPE; }
    }

    /** A gust is on its way: it peaks about two seconds from now and is over after five. */
    public record Gust(float strength, float dirX, float dirZ) implements CustomPacketPayload {
        public static final Type<Gust> TYPE = id("gust");
        public static final StreamCodec<ByteBuf, Gust> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Gust::strength, ByteBufCodecs.FLOAT, Gust::dirX, ByteBufCodecs.FLOAT, Gust::dirZ, Gust::new);
        @Override public Type<Gust> type() { return TYPE; }
    }

    /** The same gust, for someone standing free on the ship's deck: it leans on them. Not sent for gusts that are only for show. */
    public record Lean(float strength, float dirX, float dirZ) implements CustomPacketPayload {
        public static final Type<Lean> TYPE = id("lean");
        public static final StreamCodec<ByteBuf, Lean> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Lean::strength, ByteBufCodecs.FLOAT, Lean::dirX, ByteBufCodecs.FLOAT, Lean::dirZ, Lean::new);
        @Override public Type<Lean> type() { return TYPE; }
    }

    /** The fight with the guardian of the End temple begins or ends for this player. leap: it bursts out of the sea this moment. */
    public record Fight(boolean on, boolean leap) implements CustomPacketPayload {
        public static final Type<Fight> TYPE = id("fight");
        public static final StreamCodec<ByteBuf, Fight> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Fight::on, ByteBufCodecs.BOOL, Fight::leap, Fight::new);
        @Override public Type<Fight> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("5");
        r.playToClient(Sea.TYPE, Sea.CODEC, (p, c) -> com.raftime.endlessocean.client.ClientState.receive(p));
        r.playToClient(Chart.TYPE, Chart.CODEC, (p, c) -> Ocean.client().chart(p.isles()));
        r.playToClient(InSight.TYPE, InSight.CODEC, (p, c) -> com.raftime.endlessocean.client.ClientState.receive(p));
        r.playToClient(StationState.TYPE, StationState.CODEC, (p, c) -> com.raftime.endlessocean.client.ClientState.receive(p));
        r.playToClient(Strike.TYPE, Strike.CODEC, (p, c) -> com.raftime.endlessocean.client.StormSky.strike(p));
        r.playToClient(Gust.TYPE, Gust.CODEC, (p, c) -> com.raftime.endlessocean.client.StormSky.gust(p));
        r.playToClient(Lean.TYPE, Lean.CODEC, (p, c) -> com.raftime.endlessocean.ship.DeckWash.gust(p.strength(), p.dirX(), p.dirZ(), c.player().level().getGameTime()));
        r.playToClient(Fight.TYPE, Fight.CODEC, (p, c) -> com.raftime.endlessocean.client.music.Music.receive(p));
        r.playToServer(Input.TYPE, Input.CODEC, Net::input);
        r.playToServer(AcceptReturn.TYPE, AcceptReturn.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) Voyage.acceptRescue(s); });
    }

    private static void input(Input p, IPayloadContext c) {
        if (!(c.player() instanceof ServerPlayer s)) return;
        if (p.leave) { ShipControl.leave(s); return; }
        ShipControl.Station st = ShipControl.station(s);
        if (st == null || !Float.isFinite(p.yaw) || !Float.isFinite(p.pitch)) return;
        st.left = p.left; st.right = p.right; st.fire |= p.fire; st.yaw = p.yaw; st.pitch = net.minecraft.util.Mth.clamp(p.pitch, -90, 90);
    }

    public static void sendStation(ServerPlayer p, BlockPos pos, boolean on) { PacketDistributor.sendToAllPlayers(new StationState(p.getUUID(), pos, on)); }

    public static void sendAll(ServerLevel l, CustomPacketPayload p) { for (ServerPlayer s : l.players()) PacketDistributor.sendToPlayer(s, p); }

    public static void syncSea(ServerLevel l) {
        if (l.getGameTime() % 4 != 0) return;
        Sea p = new Sea(true, Ocean.of(l).state.copy());
        for (ServerPlayer s : l.players()) { PacketDistributor.sendToPlayer(s, p); if ((l.getGameTime() + s.getId() * 4L) % 100 == 0) chart(s); }
    }
    private static void chart(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new Chart(Ocean.chart(p.serverLevel(), p.getBlockX(), p.getBlockZ(), 1600))); }

    private static final double SIGHT = 288;
    private static final java.util.Set<UUID> SEEING = new java.util.HashSet<>();
    public static void syncShips(ServerLevel l, Fleet f) {
        if (l.getGameTime() % 4 != 0 || l.players().isEmpty()) return;
        java.util.List<Ship> all = new java.util.ArrayList<>(); java.util.List<Vessel> of = new java.util.ArrayList<>();
        for (Vessel v : f.all()) {
            var s = v.sub(l); if (s == null || v.building) continue; /* nobody hears of a ship before she is whole */ float flood = Ships.profile(s).flood;
            all.add(new Ship(v.id, v.heart(s), v.facing.get3DDataValue(), (float) v.rudder, v.anchorProgress, v.anchorDown, v.holding, v.ironX, v.ironZ, (float) v.speed(), flood, v.holes.toLongArray(), Fittings.armoured(v))); of.add(v);
        }
        for (ServerPlayer p : l.players()) {
            java.util.List<Ship> seen = new java.util.ArrayList<>(); for (int i = 0; i < all.size(); i++) if (of.get(i).at.distanceToSqr(p.position()) < SIGHT * SIGHT) seen.add(all.get(i));
            // the empty list is sent once, so that the last ship goes too
            if (!seen.isEmpty() || SEEING.contains(p.getUUID())) PacketDistributor.sendToPlayer(p, new InSight(seen));
            if (seen.isEmpty()) SEEING.remove(p.getUUID()); else SEEING.add(p.getUUID());
        }
    }
    public static void syncAll(ServerPlayer p) {
        ServerLevel l = p.serverLevel(); Ocean o = Ocean.of(l);
        PacketDistributor.sendToPlayer(p, new Sea(o.appliesTo(l), o.state.copy())); chart(p); PacketDistributor.sendToPlayer(p, new InSight(java.util.List.of()));
        ShipControl.stations((who, pos) -> PacketDistributor.sendToPlayer(p, new StationState(who, pos, true)));
    }
}
