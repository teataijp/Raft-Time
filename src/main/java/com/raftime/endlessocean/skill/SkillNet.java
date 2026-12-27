package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/** What clients are told about skills: that one was used, where, and small signs. They draw everything from the data they have themselves. */
public final class SkillNet {
    private SkillNet() {}
    public static final int HIT = 0, BLOCK = 1, HEAL = 2, MARK = 3, GIFT = 4, RISE = 5, BURST = 6, RING = 7, GHOST = 8, LAMP = 9, MINE = 10, LINE = 11, SLASH = 12, FAN = 13, ORBIT = 14, END = 15; private static final double FAR = 64;
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(String n) { return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, n)); }
    private static void vec(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); } private static Vec3 vec(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }
    private static void spot(FriendlyByteBuf b, Spot s) { b.writeBoolean(s.ship() != null); if (s.ship() != null) b.writeUUID(s.ship()); vec(b, s.at()); } private static Spot spot(FriendlyByteBuf b) { return new Spot(b.readBoolean() ? b.readUUID() : null, vec(b)); }

    /** A skill was used. dir, end and strikes are in the measure of the ground of from. */
    public record Cast(int kit, int body, int foe, Spot from, Vec3 dir, Vec3 end, int[] ids, List<Vec3> strikes) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = named("skill_cast");
        public static final StreamCodec<FriendlyByteBuf, Cast> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.kit); b.writeVarInt(p.body); b.writeVarInt(p.foe); spot(b, p.from); vec(b, p.dir); vec(b, p.end); b.writeVarIntArray(p.ids); b.writeVarInt(p.strikes.size()); for (Vec3 v : p.strikes) vec(b, v); },
                b -> { int k = b.readVarInt(), a = b.readVarInt(), f = b.readVarInt(); Spot s = spot(b); Vec3 d = vec(b), e = vec(b); int[] i = b.readVarIntArray(64); int n = Math.min(32, b.readVarInt()); List<Vec3> l = new ArrayList<>(); for (int q = 0; q < n; q++) l.add(vec(b)); return new Cast(k, a, f, s, d, e, i, l); });
        @Override public Type<Cast> type() { return TYPE; }
    }
    /** A small sign on a creature or at a place, or a line between two. */
    public record Puff(int kind, int colour, int on, int to, Spot at, float size, int ticks) implements CustomPacketPayload {
        public static final Type<Puff> TYPE = named("skill_puff");
        public static final StreamCodec<FriendlyByteBuf, Puff> CODEC = StreamCodec.of((b, p) -> { b.writeByte(p.kind); b.writeInt(p.colour); b.writeVarInt(p.on + 1); b.writeVarInt(p.to + 1); spot(b, p.at); b.writeFloat(p.size); b.writeVarInt(p.ticks); }, b -> new Puff(b.readByte(), b.readInt(), b.readVarInt() - 1, b.readVarInt() - 1, spot(b), b.readFloat(), b.readVarInt()));
        @Override public Type<Puff> type() { return TYPE; }
    }
    /** A shot of a basic attack sets out. */
    public record Fly(int kit, int id, int body, boolean back, Vec3 at, Vec3 v, float g) implements CustomPacketPayload {
        public static final Type<Fly> TYPE = named("skill_fly");
        public static final StreamCodec<FriendlyByteBuf, Fly> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.kit); b.writeVarInt(p.id); b.writeVarInt(p.body); b.writeBoolean(p.back); vec(b, p.at); vec(b, p.v); b.writeFloat(p.g); }, b -> new Fly(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), vec(b), vec(b), b.readFloat()));
        @Override public Type<Fly> type() { return TYPE; }
    }
    /** What clients do with it, set by the client itself. */
    public static java.util.function.Consumer<CustomPacketPayload> client = p -> {};
    public static void register(RegisterPayloadHandlersEvent e) { var r = e.registrar("3"); r.playToClient(Cast.TYPE, Cast.CODEC, (p, c) -> client.accept(p)); r.playToClient(Puff.TYPE, Puff.CODEC, (p, c) -> client.accept(p)); r.playToClient(Fly.TYPE, Fly.CODEC, (p, c) -> client.accept(p)); }

    /** Counts what is sent, for the test. */
    public static int sent;
    private static void send(ServerLevel l, Vec3 at, CustomPacketPayload p) { sent++; for (ServerPlayer q : l.players()) if (q.position().distanceToSqr(at) < FAR * FAR && q.connection != null) PacketDistributor.sendToPlayer(q, p); }
    static void cast(Moves.Use u) {
        LivingEntity b = u.h.body(); int[] i = new int[Math.min(24, u.ids.size())]; for (int k = 0; k < i.length; k++) i[k] = u.ids.get(k); send(u.l, b.position(), new Cast(u.h.kit.number, b.getId(), u.foe == null ? -1 : u.foe.getId(), u.from, u.dir, u.end, i, List.copyOf(u.strikes.size() > 32 ? u.strikes.subList(0, 32) : u.strikes)));
        SoundEvent s = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "skill_" + u.s.sound())); if (s != null) u.l.playSound(null, b.getX(), b.getY(), b.getZ(), s, SoundSource.NEUTRAL, 0.9f, 0.96f + u.l.random.nextFloat() * 0.08f);
    }
    static void puff(ServerLevel l, int kind, int colour, Entity on, Spot at, float size, int ticks) { SkillTest.saw(kind); Vec3 w = on != null ? on.position() : at.world(l); send(l, w, new Puff(kind, colour, on == null ? -1 : on.getId(), -1, on != null ? new Spot(null, on.position()) : at, size, ticks)); }
    static void line(ServerLevel l, int colour, Entity a, Entity b, int ticks) { send(l, a.position(), new Puff(LINE, colour, a.getId(), b.getId(), new Spot(null, a.position()), 1, ticks)); }
    static void swing(Hand h, LivingEntity e, float r) { send(h.level(), h.body().position(), new Puff(SLASH, h.kit.colours[0], h.body().getId(), e.getId(), new Spot(null, h.body().position()), r, 6)); }
    static void fan(Hand h, Vec3 d, float r) { send(h.level(), h.body().position(), new Puff(FAN, h.kit.colours[0], h.body().getId(), -1, new Spot(null, d), r, 10)); }
    static void orbit(Hand h, Step s, int left) { send(h.level(), h.body().position(), new Puff(ORBIT, h.kit.number, h.body().getId(), left, new Spot(null, h.body().position()), s.num("radius"), 45)); }
    static void fly(Moves.Shot s) { send(s.l, s.at, new Fly(s.h.kit.number, s.id, s.h.body().getId(), s.back, s.at, s.v, (float) s.g)); }
    static void end(Moves.Shot s, boolean hit) { send(s.l, s.at, new Puff(END, s.h.kit.colours[1], s.id, -1, new Spot(null, s.at), hit ? 1 : 0, 8)); }
}
