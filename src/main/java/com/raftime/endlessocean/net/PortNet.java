package com.raftime.endlessocean.net;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/** The Port Bench between client and server: the list of ships, orders, and the light over a ship that has arrived. */
public final class PortNet {
    private PortNet() {}
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String n) { return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, n)); }

    /** One ship as the bench shows her. distance is -1 when she is stored or in another dimension. A reason is empty when the order can be given. */
    public record Row(UUID id, Component name, String owner, boolean mine, boolean stored, String dimension, int distance, int blocks, int condition, int water, int crew, boolean plated, int w, int h, byte[] picture, Optional<Component> busy, Optional<Component> noStore, Optional<Component> noSummon) {
        static void write(RegistryFriendlyByteBuf b, Row r) {
            b.writeUUID(r.id); ComponentSerialization.STREAM_CODEC.encode(b, r.name); b.writeUtf(r.owner); b.writeBoolean(r.mine); b.writeBoolean(r.stored); b.writeUtf(r.dimension); b.writeVarInt(r.distance + 1); b.writeVarInt(r.blocks); b.writeVarInt(r.condition); b.writeVarInt(r.water); b.writeVarInt(r.crew); b.writeBoolean(r.plated); b.writeVarInt(r.w); b.writeVarInt(r.h); b.writeByteArray(r.picture);
            for (Optional<Component> c : List.of(r.busy, r.noStore, r.noSummon)) ComponentSerialization.OPTIONAL_STREAM_CODEC.encode(b, c);
        }
        static Row read(RegistryFriendlyByteBuf b) {
            return new Row(b.readUUID(), ComponentSerialization.STREAM_CODEC.decode(b), b.readUtf(), b.readBoolean(), b.readBoolean(), b.readUtf(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readByteArray(65536), ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(b), ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(b), ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(b));
        }
    }
    /** open: put the screen up; otherwise only refresh one that is. */
    public record Ledger(BlockPos bench, boolean open, List<Row> ships) implements CustomPacketPayload {
        public static final Type<Ledger> TYPE = id("port");
        public static final StreamCodec<RegistryFriendlyByteBuf, Ledger> CODEC = StreamCodec.of((b, p) -> { b.writeBlockPos(p.bench); b.writeBoolean(p.open); b.writeVarInt(p.ships.size()); for (Row r : p.ships) Row.write(b, r); }, b -> { BlockPos at = b.readBlockPos(); boolean o = b.readBoolean(); int n = b.readVarInt(); List<Row> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(Row.read(b)); return new Ledger(at, o, l); });
        @Override public Type<Ledger> type() { return TYPE; }
    }
    /** What came of an order. */
    public record Word(Component text) implements CustomPacketPayload {
        public static final Type<Word> TYPE = id("port_word"); public static final StreamCodec<RegistryFriendlyByteBuf, Word> CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Word::text, Word::new);
        @Override public Type<Word> type() { return TYPE; }
    }
    /** A light over a ship that has arrived, for whoever called her. It follows the ship while she is in sight. */
    public record Beacon(UUID ship, double x, double y, double z, int ticks) implements CustomPacketPayload {
        public static final Type<Beacon> TYPE = id("port_beacon"); public static final StreamCodec<RegistryFriendlyByteBuf, Beacon> CODEC = StreamCodec.of((b, p) -> { b.writeUUID(p.ship); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.ticks); }, b -> new Beacon(b.readUUID(), b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));
        @Override public Type<Beacon> type() { return TYPE; }
    }
    /** order 0 asks for the list again, 1 stores, 2 summons. */
    public record Order(BlockPos bench, UUID ship, int order) implements CustomPacketPayload {
        public static final Type<Order> TYPE = id("port_order"); public static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = StreamCodec.of((b, p) -> { b.writeBlockPos(p.bench); b.writeUUID(p.ship); b.writeByte(p.order); }, b -> new Order(b.readBlockPos(), b.readUUID(), b.readByte()));
        @Override public Type<Order> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1"); r.playToClient(Ledger.TYPE, Ledger.CODEC, (p, c) -> com.raftime.endlessocean.client.PortClient.receive(p)); r.playToClient(Word.TYPE, Word.CODEC, (p, c) -> com.raftime.endlessocean.client.PortClient.receive(p)); r.playToClient(Beacon.TYPE, Beacon.CODEC, (p, c) -> com.raftime.endlessocean.client.PortClient.receive(p));
        r.playToServer(Order.TYPE, Order.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) order(s, p); });
    }
    private static void order(ServerPlayer p, Order o) {
        if (!p.serverLevel().isLoaded(o.bench) || !p.serverLevel().getBlockState(o.bench).is(Reg.PORT_BENCH.get()) || Ships.worldCenter(p.serverLevel(), o.bench).distanceTo(p.position()) > 9) return;
        if (o.order == 1 || o.order == 2) { Component no = Port.order(p, o.bench, o.ship, o.order == 2); if (no != null) PacketDistributor.sendToPlayer(p, new Word(no)); } show(p, o.bench, false);
    }

    public static List<Row> rows(ServerPlayer p, BlockPos bench) {
        List<Row> out = new ArrayList<>();
        for (Vessel v : Port.ships(p)) {
            if (out.size() >= 100) break; boolean stored = Port.stored(v.id); ServerLevel at = stored ? null : Fleet.where(p.server, v.id); if (!stored && at == null) continue; Look k = v.look(at);
            out.add(new Row(v.id, Fleet.title(v), v.ownerName, p.getUUID().equals(v.owner), stored, at == null ? "" : at.dimension().location().toString(), at == p.serverLevel() ? (int) v.at.distanceTo(p.position()) : -1, k.blocks(), k.condition(), (int) Math.ceil(v.water), Port.crew(v), Fittings.armoured(v), k.w(), k.h(), k.px(),
                    Optional.ofNullable(Port.progress(v.id)), Optional.ofNullable(Port.refusal(p, bench, v.id, false)), Optional.ofNullable(Port.refusal(p, bench, v.id, true))));
        }
        return out;
    }
    public static void show(ServerPlayer p, BlockPos bench, boolean open) { PacketDistributor.sendToPlayer(p, new Ledger(bench, open, rows(p, bench))); }
}
