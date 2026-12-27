package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/** What clients need to point at ships, and the pointing itself. */
public final class CrewNet {
    private CrewNet() {}
    /** The player points at a ship. */
    public record Point(UUID ship) implements CustomPacketPayload {
        public static final Type<Point> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "point"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Point> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Point::ship, Point::new);
        @Override public Type<Point> type() { return TYPE; }
    }
    /** Ships in sight that can be marked, those of the own team, and the marked one with its name. */
    public record Sight(List<UUID> foes, List<UUID> own, Optional<UUID> mark, Component name) implements CustomPacketPayload {
        public static final Type<Sight> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Sight::foes, UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Sight::own, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Sight::mark, ComponentSerialization.STREAM_CODEC, Sight::name, Sight::new);
        @Override public Type<Sight> type() { return TYPE; }
    }
    /** What the player at the wheel asks for. */
    public record Act(int what) implements CustomPacketPayload {
        public static final int MENU = 0, ANCHOR = 1, REPAIRS = 2, FREE = 3;
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Act::what, Act::new);
        @Override public Type<Act> type() { return TYPE; }
    }
    /** A new name for the ship whose wheel the player holds. */
    public record Name(String name) implements CustomPacketPayload {
        public static final Type<Name> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "name"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Name> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Name::name, Name::new);
        @Override public Type<Name> type() { return TYPE; }
    }
    /** What the action wheel has to know: the ship's name, whether she has a winch, Echoes aboard that answer to this player, and their orders. */
    public record Helm(UUID ship, String name, boolean winch, int hands, boolean repairs) implements CustomPacketPayload {
        public static final Type<Helm> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "helm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Helm> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Helm::ship, ByteBufCodecs.stringUtf8(64), Helm::name, ByteBufCodecs.BOOL, Helm::winch, ByteBufCodecs.VAR_INT, Helm::hands, ByteBufCodecs.BOOL, Helm::repairs, Helm::new);
        @Override public Type<Helm> type() { return TYPE; }
    }
    /** One berth: what it says, seconds to wait, whose Echo it is, and whether that is the one who looks. */
    public record Berth(int state, int secs, String owner, boolean yours) {
        static final StreamCodec<RegistryFriendlyByteBuf, Berth> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Berth::state, ByteBufCodecs.VAR_INT, Berth::secs, ByteBufCodecs.STRING_UTF8, Berth::owner, ByteBufCodecs.BOOL, Berth::yours, Berth::new);
    }
    /** Upgrade papers aboard by kind, what they give now and what one more would add, as shares; owner when the one who looks may take them out. */
    public record Papers(boolean owner, List<Integer> count, List<Double> now, List<Double> next) {
        static final StreamCodec<RegistryFriendlyByteBuf, Papers> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Papers::owner, ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list(8)), Papers::count, ByteBufCodecs.DOUBLE.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list(8)), Papers::now, ByteBufCodecs.DOUBLE.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list(8)), Papers::next, Papers::new);
    }
    /** The ship as the menu shows it. figures: size, weight, share of the hull that is whole, worn blocks, holes, water in the hold (percent), sails set, sails, berths. */
    public record Book(int window, String name, boolean mine, boolean repairs, float speed, int[] figures, int[] needs, List<Berth> berths, List<Component> guests, Papers papers) implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "book"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Book> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.window); b.writeUtf(p.name); b.writeBoolean(p.mine); b.writeBoolean(p.repairs); b.writeFloat(p.speed); b.writeVarIntArray(p.figures); b.writeVarIntArray(p.needs);
            Berth.CODEC.apply(ByteBufCodecs.list(16)).encode(b, p.berths); ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(64)).encode(b, p.guests); Papers.CODEC.encode(b, p.papers);
        }, b -> new Book(b.readVarInt(), b.readUtf(), b.readBoolean(), b.readBoolean(), b.readFloat(), b.readVarIntArray(), b.readVarIntArray(), Berth.CODEC.apply(ByteBufCodecs.list(16)).decode(b), ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(64)).decode(b), Papers.CODEC.decode(b)));
        @Override public Type<Book> type() { return TYPE; }
        boolean like(Book o) { return o != null && window == o.window && name.equals(o.name) && mine == o.mine && repairs == o.repairs && Math.abs(speed - o.speed) < 0.05 && Arrays.equals(figures, o.figures) && Arrays.equals(needs, o.needs) && berths.equals(o.berths) && guests.equals(o.guests) && papers.equals(o.papers); }
    }

    private static Vessel wheel(ServerPlayer p) {
        var s = ShipControl.station(p); if (s == null || !(p.serverLevel().getBlockState(s.pos).getBlock() instanceof com.raftime.endlessocean.block.ShipWheelBlock)) return null;
        Vessel v = Fleet.at(p.serverLevel(), s.pos); return v == null || v.core == null || v.sinking || !Diplomacy.maySteer(v, p) ? null : v;
    }
    public static void act(ServerPlayer p, int what) {
        Vessel v = wheel(p); ServerLevel l = p.serverLevel(); if (v == null) return;
        switch (what) {
            case Act.MENU -> ShipMenu.open(p, v);
            case Act.ANCHOR -> { var w = v.winch != null && v.winches.contains(v.winch) ? v.winch : v.winches.isEmpty() ? null : v.winches.get(0); if (w == null) Crews.say(p, "endlessocean.helm.no_winch"); else ShipControl.toggleAnchor(l, v, w); }
            case Act.REPAIRS, Act.FREE -> {
                if (!Diplomacy.owns(v, p.getUUID())) { Crews.say(p, "endlessocean.ship.not_yours", Fleet.title(v)); return; } if (Crews.hands(v.id).isEmpty()) { Crews.say(p, "endlessocean.crew.nobody"); return; }
                Berths.order(l, v, what == Act.REPAIRS); for (ServerPlayer q : v.crew) if (Diplomacy.owns(v, q.getUUID())) Crews.say(q, what == Act.REPAIRS ? "endlessocean.crew.repairs" : "endlessocean.crew.free");
                l.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, what == Act.REPAIRS ? 0.9f : 1.3f);
            }
            default -> {}
        }
    }
    public static void name(ServerPlayer p, String name) { Vessel v = wheel(p); if (v != null) Fleet.rename(p.serverLevel(), v, net.minecraft.util.StringUtil.filterText(name).strip()); }

    private static final Map<UUID, Helm> TOLD = new HashMap<>();
    /** Tells everybody at a wheel what they can order. */
    static void helm(net.minecraft.server.MinecraftServer srv) {
        Set<UUID> at = new HashSet<>();
        ShipControl.stations((u, pos) -> {
            ServerPlayer p = srv.getPlayerList().getPlayer(u); Vessel v = p == null ? null : wheel(p); if (v == null) return; at.add(u);
            Helm now = new Helm(v.id, v.name, !v.winches.isEmpty(), Diplomacy.owns(v, u) ? Crews.hands(v.id).size() : 0, Berths.repairs(p.serverLevel(), v.id)); if (!now.equals(TOLD.put(u, now))) PacketDistributor.sendToPlayer(p, now);
        });
        TOLD.keySet().retainAll(at);
    }

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("4"); r.playToClient(Battle.TYPE, Battle.CODEC, (p, c) -> CrewClient.receive(p)); r.playToClient(Enemies.TYPE, Enemies.CODEC, (p, c) -> CrewClient.receive(p)); r.playToClient(Helm.TYPE, Helm.CODEC, (p, c) -> ActionWheel.receive(p)); r.playToClient(Book.TYPE, Book.CODEC, (p, c) -> { if (c.player().containerMenu instanceof ShipMenu m && m.containerId == p.window()) m.book = p; });
        r.playToServer(Act.TYPE, Act.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer q) act(q, p.what()); }); r.playToServer(Name.TYPE, Name.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer q) name(q, p.name()); });
        r.playToClient(Sight.TYPE, Sight.CODEC, (p, c) -> CrewClient.receive(p)); r.playToServer(Point.TYPE, Point.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer s) Crews.point(s, p.ship()); });
    }
    /** An enemy ship near by, as her label shows her: class, level, what is left of the hull in percent, how dangerous she is for this player (0 to 3), and whether she is after somebody. */
    public record Enemy(UUID ship, int type, int level, int hull, int danger, boolean hostile, String name) {
        static final StreamCodec<RegistryFriendlyByteBuf, Enemy> CODEC = StreamCodec.of((b, e) -> { b.writeUUID(e.ship); b.writeByte(e.type); b.writeByte(e.level); b.writeByte(e.hull); b.writeByte(e.danger); b.writeBoolean(e.hostile); b.writeUtf(e.name, 64); }, b -> new Enemy(b.readUUID(), b.readByte(), b.readByte(), b.readByte(), b.readByte(), b.readBoolean(), b.readUtf(64)));
    }
    public record Enemies(List<Enemy> ships) implements CustomPacketPayload {
        public static final Type<Enemies> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "enemies"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Enemies> CODEC = Enemy.CODEC.apply(ByteBufCodecs.list(64)).map(Enemies::new, Enemies::ships);
        @Override public Type<Enemies> type() { return TYPE; }
    }
    /** Whether pirates are attacking this player right now, and which of the songs belongs to that battle. */
    public record Battle(boolean on, int song) implements CustomPacketPayload {
        public static final Type<Battle> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "battle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Battle> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Battle::on, ByteBufCodecs.VAR_INT, Battle::song, Battle::new);
        @Override public Type<Battle> type() { return TYPE; }
    }
    private static final Set<UUID> FIGHTING = new HashSet<>();
    static void battles(net.minecraft.server.MinecraftServer s) { FIGHTING.removeIf(u -> s.getPlayerList().getPlayer(u) == null); for (ServerPlayer p : s.getPlayerList().getPlayers()) { boolean on = Raiders.battling(p); if (on == FIGHTING.contains(p.getUUID())) continue; if (on) FIGHTING.add(p.getUUID()); else FIGHTING.remove(p.getUUID()); PacketDistributor.sendToPlayer(p, new Battle(on, Raiders.song(p))); } }
    private static final Map<UUID, Enemies> SHOWN = new HashMap<>();
    static void enemies(ServerLevel l, Fleet f) {
        for (ServerPlayer p : l.players()) { Enemies now = new Enemies(Raiders.seen(l, f, p)), was = SHOWN.get(p.getUUID()); if (now.equals(was) || was == null && now.ships.isEmpty()) continue; if (now.ships.isEmpty()) SHOWN.remove(p.getUUID()); else SHOWN.put(p.getUUID(), now); PacketDistributor.sendToPlayer(p, now); }
    }
    private static final Map<UUID, Sight> SENT = new HashMap<>();
    static void clear() { SENT.clear(); TOLD.clear(); SHOWN.clear(); FIGHTING.clear(); }
    static void sync(ServerLevel l, Fleet f) {
        SENT.keySet().removeIf(id -> l.getServer().getPlayerList().getPlayer(id) == null); SHOWN.keySet().removeIf(id -> l.getServer().getPlayerList().getPlayer(id) == null);
        for (ServerPlayer p : l.players()) {
            List<UUID> foes = new ArrayList<>(), own = new ArrayList<>(); UUID mark = null;
            for (Vessel v : f.all()) { if (foes.size() + own.size() > 250) break; if (v.at.distanceToSqr(p.position()) > 180 * 180 || !v.loaded(l)) continue; if (Rules.target(l, p.getUUID(), v)) foes.add(v.id); else if (Diplomacy.owns(v, p.getUUID())) { own.add(v.id); Company c = Crews.company(v.id); if (c != null && c.mark != null) mark = c.mark; } }
            Vessel m = f.get(mark); Sight now = new Sight(foes, own, Optional.ofNullable(m == null ? null : mark), m == null ? Component.empty() : Fleet.title(m)); if (now.equals(SENT.put(p.getUUID(), now))) continue; PacketDistributor.sendToPlayer(p, now);
        }
    }
}
