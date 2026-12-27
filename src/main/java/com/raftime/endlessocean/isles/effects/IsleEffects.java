package com.raftime.endlessocean.isles.effects;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.util.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.*;

/**
 * Smoke, steam, spray and lights at the places the island designs name with hook(). Vanilla particles, each sent only to the players who can see it, and no sound.
 * A player looks for places every five seconds; between looks only the places already found are drawn, so nobody near an island costs next to nothing.
 */
public final class IsleEffects {
    private IsleEffects() {}
    /** far = blocks from which it is drawn, high = the same up and down. */
    public enum Kind { SMOKE(170, 140), STEAM(110, 60), FUMAROLE(72, 40), MIST(48, 40), FIREFLIES(56, 32), BLOWHOLE(72, 48), SURF(40, 24), SPARKLE(64, 70); final int far, high; Kind(int far, int high) { this.far = far; this.high = high; } }
    public record Spot(Kind kind, BlockPos pos, double r) {}
    private static final int STEP = 5, LOOK = 100, MOST = 12; // most places drawn for one player at once
    private static final Map<String, Kind> NAMES = new HashMap<>(); static { for (Kind k : Kind.values()) NAMES.put(k.name().toLowerCase(Locale.ROOT), k); }
    private static final ParticleOptions FIREFLY = new DustParticleOptions(new Vector3f(.80f, 1f, .32f), .55f);
    private static final Set<Block> CRYSTAL = Set.of(Blocks.AMETHYST_BLOCK, Blocks.HONEYCOMB_BLOCK, Blocks.GLOWSTONE, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.SEA_LANTERN, Blocks.WAXED_OXIDIZED_COPPER);
    /** What each player has near. Only touched by the server thread. */
    private static final Map<UUID, List<Spot>> NEAR = new HashMap<>();
    /** Packets sent per kind, for the test. */
    public static final int[] SENT = new int[Kind.values().length];

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.players().isEmpty() || !EOConfig.ISLE_EFFECTS.get()) return; long t = l.getGameTime(); Atlas a = null;
        for (ServerPlayer p : l.players()) {
            long own = t + p.getId(); if (own % STEP != 0) continue; // players take turns
            if (own % LOOK == 0) { if (a == null && (a = Isles.of(l)) == null) return; NEAR.put(p.getUUID(), look(l, p)); }
            List<Spot> s = NEAR.get(p.getUUID()); if (s != null) for (Spot q : s) if (sees(p, q)) draw(l, p, q, t);
        }
    }
    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent e) { NEAR.remove(e.getEntity().getUUID()); }
    @SubscribeEvent
    public static void move(PlayerEvent.PlayerChangedDimensionEvent e) { NEAR.remove(e.getEntity().getUUID()); }

    /** Places worth watching from here, nearest first. Never makes an island be drawn. */
    public static List<Spot> look(ServerLevel l, ServerPlayer p) {
        List<Spot> o = new ArrayList<>(); BlockPos b = p.blockPosition();
        for (Isle i : Isles.near(l, b, 600)) { if (!i.drawn() || Math.max(Math.abs(i.x - b.getX()), Math.abs(i.z - b.getZ())) > i.size() / 2 + 220) continue; List<Isle.Place> all = i.placesNow(); if (all == null) continue;
            for (Isle.Place q : all) { Kind k = q.kind().equals(Anchor.HOOK) ? NAMES.get(q.arg()) : null; if (k != null && Math.hypot(q.pos().getX() - b.getX(), q.pos().getZ() - b.getZ()) < k.far + 50) o.add(new Spot(k, q.pos(), Math.max(1, q.r()))); } }
        o.sort(Comparator.comparingDouble(q -> q.pos.distSqr(b))); return o.size() > MOST ? List.copyOf(o.subList(0, MOST)) : List.copyOf(o);
    }
    private static boolean sees(ServerPlayer p, Spot s) { double dx = p.getX() - s.pos.getX(), dz = p.getZ() - s.pos.getZ(); return Math.abs(p.getY() - s.pos.getY()) < s.kind.high && dx * dx + dz * dz < (double) s.kind.far * s.kind.far; }

    private static void draw(ServerLevel l, ServerPlayer p, Spot s, long t) {
        RandomSource r = l.random; long beat = t / STEP; double x = s.pos.getX() + .5, y = s.pos.getY(), z = s.pos.getZ() + .5, g = r.nextDouble() * Mth.TWO_PI, d = Math.sqrt(r.nextDouble()) * s.r, X = x + Math.cos(g) * d, Z = z + Math.sin(g) * d;
        switch (s.kind) {
            case SMOKE -> { if (beat % 3 == 0 || s.r > 6) one(l, p, s, s.r > 6 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, true, X, y, Z, r.nextGaussian() * .01, .06 + r.nextDouble() * .04, r.nextGaussian() * .01); }
            case STEAM -> { one(l, p, s, ParticleTypes.CLOUD, true, X, y + .3, Z, r.nextGaussian() * .02, .10 + r.nextDouble() * .08, r.nextGaussian() * .02); if (beat % 4 == 0) one(l, p, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, X, y + .5, Z, 0, .07, 0); }
            case FUMAROLE -> { if (beat % 3 == 0) one(l, p, s, ParticleTypes.WHITE_SMOKE, true, x + r.nextGaussian() * .5, y + .2, z + r.nextGaussian() * .5, 0, .09, 0); if (beat % 8 == 0) one(l, p, s, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y + .3, z, 0, .05, 0); }
            case MIST -> { many(l, p, s, ParticleTypes.SPLASH, X, y + .2, Z, 5, .9, .2, .9); if (beat % 2 == 0) one(l, p, s, ParticleTypes.CLOUD, false, X, y + .4, Z, r.nextGaussian() * .03, .03, r.nextGaussian() * .03); }
            case FIREFLIES -> { if (l.getSkyDarken() >= 5 && !l.isRaining()) for (int i = 0; i < 2; i++) { double a = r.nextDouble() * Mth.TWO_PI, q = Math.sqrt(r.nextDouble()) * s.r; many(l, p, s, FIREFLY, x + Math.cos(a) * q, y + r.nextDouble() * 5, z + Math.sin(a) * q, 1, .1, .1, .1); } }
            case BLOWHOLE -> { long k = Math.floorMod(beat + s.pos.hashCode(), 40L); if (k < 4) { many(l, p, s, ParticleTypes.SPLASH, x, y + 1 + k, z, 14, .5, .8, .5); for (int i = 0; i < 3; i++) one(l, p, s, ParticleTypes.CLOUD, true, x + r.nextGaussian() * .4, y + .5, z + r.nextGaussian() * .4, r.nextGaussian() * .04, .35 + r.nextDouble() * .25, r.nextGaussian() * .04); } } // breathes every ten seconds
            case SURF -> { if (beat % 6 < 2) { many(l, p, s, ParticleTypes.SPLASH, x + Math.cos(g) * s.r, y + .3, z + Math.sin(g) * s.r, 8, .8, .3, .8); } }
            case SPARKLE -> { // a column near the player, and in it the highest crystal under open air: single blocks at random hardly ever hit one
                boolean lit = false; for (int i = 0; i < 6 && !lit; i++) {
                    int qx = p.getBlockX() + r.nextInt(33) - 16, qz = p.getBlockZ() + r.nextInt(33) - 16; if (Math.hypot(qx - x, qz - z) > s.r) continue; LevelChunk c = l.getChunkSource().getChunkNow(qx >> 4, qz >> 4); if (c == null) continue;
                    BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(); boolean open = false; for (int h = p.getBlockY() + 17; h >= p.getBlockY() - 8 && !lit; h--) { BlockState b = c.getBlockState(q.set(qx, h, qz)); if (open && CRYSTAL.contains(b.getBlock())) { many(l, p, s, ParticleTypes.END_ROD, qx + r.nextDouble(), h + 1.1, qz + r.nextDouble(), 1, 0, .1, 0); lit = true; } open = b.isAir(); }
                }
            }
        }
    }
    /** A single particle with its own speed: a count of 0 makes the three spreads its direction. far = also beyond 32 blocks. */
    private static void one(ServerLevel l, ServerPlayer p, Spot s, ParticleOptions k, boolean far, double x, double y, double z, double vx, double vy, double vz) { if (l.sendParticles(p, k, far, x, y, z, 0, vx, vy, vz, 1)) SENT[s.kind.ordinal()]++; }
    private static void many(ServerLevel l, ServerPlayer p, Spot s, ParticleOptions k, double x, double y, double z, int n, double dx, double dy, double dz) { if (l.sendParticles(p, k, false, x, y, z, n, dx, dy, dz, 0)) SENT[s.kind.ordinal()]++; }
}
