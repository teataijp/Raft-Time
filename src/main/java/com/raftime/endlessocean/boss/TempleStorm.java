package com.raftime.endlessocean.boss;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ocean.Ocean;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import io.netty.buffer.ByteBuf;

import java.util.*;

/** The storm that never leaves the End temple: about 700 blocks wide, calm in the middle. Waves follow it on both sides; rain and thunder are sent to those inside. */
public final class TempleStorm {
    private TempleStorm() {}
    private static final double OUT = 350, FULL = 280, EYE = 170, CALM = 128;
    private record Spot(double x, double z) {}
    private static volatile Spot server, client; private static Level home;
    /** Rain as last told to each player inside, so it comes and goes softly and is given back when they leave. */
    private static final Map<UUID, float[]> TOLD = new HashMap<>();

    public record Where(boolean there, double x, double z) implements CustomPacketPayload {
        public static final Type<Where> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "temple_storm"));
        public static final StreamCodec<ByteBuf, Where> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Where::there, ByteBufCodecs.DOUBLE, Where::x, ByteBufCodecs.DOUBLE, Where::z, Where::new);
        @Override public Type<Where> type() { return TYPE; }
    }
    /** The sea darkens before the guardian comes: told to those near it, for so many ticks. */
    public record Gloom(int ticks) implements CustomPacketPayload {
        public static final Type<Gloom> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "temple_gloom"));
        public static final StreamCodec<ByteBuf, Gloom> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gloom::ticks, Gloom::new);
        @Override public Type<Gloom> type() { return TYPE; }
    }
    private static long dark, light;
    /** Client: 0 as ever to 1 darkest, two seconds to come and four to go. */
    public static float gloom() { long t = System.currentTimeMillis(); return t > light + 4000 || dark == 0 ? 0 : (float) (smooth((t - dark) / 2000.) * (1 - smooth((t - light) / 4000.))); }
    public static void register(IEventBus bus) { bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Gloom.TYPE, Gloom.CODEC, (p, c) -> c.enqueueWork(() -> { dark = System.currentTimeMillis(); light = dark + p.ticks * 50L; })));
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Where.TYPE, Where.CODEC, (p, c) -> c.enqueueWork(() -> { client = p.there ? new Spot(p.x, p.z) : null; Ocean.client().rethink(); }))); }
    static void init() { Ocean.localStorm(TempleStorm::strength); }
    static void server(ServerLevel l, int x, int z) { home = l; server = l == null ? null : new Spot(x, z); TOLD.clear(); if (l != null) Ocean.of(l).rethink(); }

    /** 0 outside and in the eye, 1 in the thick of it. Both sides. */
    public static double strength(Level l, double x, double z) {
        Spot s = l.isClientSide ? client : server; if (s == null || l.dimension() != Level.OVERWORLD) return 0; double r = Math.hypot(x - s.x, z - s.z); return r >= OUT || r <= CALM ? 0 : r > EYE ? smooth((OUT - r) / (OUT - FULL)) : smooth((r - CALM) / (EYE - CALM));
    }
    private static double smooth(double t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    static void tick(ServerLevel l) {
        long t = l.getGameTime(); if (t % 10 != 0 || l != home) return;
        for (ServerPlayer p : l.players()) {
            Spot s = server; double k = strength(l, p.getX(), p.getZ()), far = Math.hypot(p.getX() - s.x, p.getZ() - s.z); float[] h = TOLD.get(p.getUUID()); if (h == null && far > OUT + 250) continue;
            if (h == null) { TOLD.put(p.getUUID(), h = new float[]{l.getRainLevel(1), l.getThunderLevel(1)}); PacketDistributor.sendToPlayer(p, new Where(true, s.x, s.z)); }
            float rain = (float) Math.max(l.getRainLevel(1), Math.min(1, k * 1.4)), thunder = (float) Math.max(l.getThunderLevel(1), k); boolean moved = Math.abs(rain - h[0]) > .001 || Math.abs(thunder - h[1]) > .001;
            if (moved) { h[0] += Mth.clamp(rain - h[0], -.06f, .06f); h[1] += Mth.clamp(thunder - h[1], -.06f, .06f); p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, h[0])); p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, h[1])); }
            else if (far > OUT + 300) TOLD.remove(p.getUUID());
            if (k > .4 && l.random.nextInt(14) == 0) { // bolts around the ship, for show: the danger here is the sea
                double a = l.random.nextDouble() * Math.PI * 2, r = 35 + l.random.nextDouble() * 70; BlockPos b = BlockPos.containing(p.getX() + Math.cos(a) * r, 0, p.getZ() + Math.sin(a) * r); if (!l.hasChunkAt(b)) continue; b = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, b); if (strength(l, b.getX(), b.getZ()) <= 0) continue;
                LightningBolt e = EntityType.LIGHTNING_BOLT.create(l); if (e != null) { e.moveTo(b.getX() + .5, b.getY(), b.getZ() + .5); e.setVisualOnly(true); l.addFreshEntity(e); }
            }
        }
        if (t % 1200 == 0) TOLD.keySet().removeIf(id -> l.getServer().getPlayerList().getPlayer(id) == null || l.getServer().getPlayerList().getPlayer(id).level() != l);
    }
}
