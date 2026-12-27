package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.ship.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * The door to the skills, for the server. Whoever has a Caster calls tick once a tick, strike whenever its basic attack is due, and gone when it
 * leaves. The active skill starts by itself when it makes sense; passive ones need no call.
 */
public final class Skills {
    private Skills() {}
    static final Map<UUID, Hand> HANDS = new LinkedHashMap<>();
    /** The level at which skills stop growing: attack goes on, but no hold or blast grows without end on servers that lift the limit. */
    public static final int TOP = 100;

    static Hand hand(Entity e) { return HANDS.isEmpty() || e == null ? null : HANDS.get(e.getUUID()); }
    private static Hand hand(Caster c) { Hand h = HANDS.get(c.body().getUUID()); if (h == null || h.caster != c || !h.kit.id.equals(c.kit())) { Kit k = Kit.of(c.kit()); if (k == null) return null; h = new Hand(c, k); HANDS.put(c.body().getUUID(), h); } return h; }

    public static Kit of(String kit) { return Kit.of(kit); }
    /** Once a tick. target is whoever it fights, or null. */
    public static void tick(Caster c, LivingEntity target) { if (!(c.body().level() instanceof ServerLevel)) return; Hand h = hand(c); if (h != null) { long t = System.nanoTime(); h.tick(target); cost += System.nanoTime() - t; } }
    /** One basic attack, by hand or from afar, with all that belongs to it. False when it cannot be done now. */
    public static boolean strike(Caster c, LivingEntity target) { if (!(c.body().level() instanceof ServerLevel) || target == null) return false; Hand h = hand(c); return h != null && h.strike(target); }
    /** From how far the basic attack works, measured between the edges of both. */
    public static double reach(Caster c) { Hand h = hand(c); return h == null ? 2 : h.reach(); }
    /** Ticks between two basic attacks, from what the Echo has by itself. */
    public static int pace(Caster c, int ticks) { Hand h = hand(c); return h == null ? ticks : Math.max(4, Math.round(ticks / (1 + h.harm().stat("haste") / 100) * (1 + h.harm().handicap("tired") / 100))); }
    /** A skill moves or holds the body: let it be. */
    public static boolean busy(Caster c) { Hand h = hand(c); return h != null && h.busy(); }
    /** Whether something holds or stuns the body. */
    public static boolean held(Caster c) { Harm h = Harm.at(c.body()); return h != null && (h.held() || h.stunned()); }
    /** 0 just used, 1 ready. Skills that act by themselves are always ready. */
    public static float cooldown(Caster c, int skill) { Hand h = hand(c); return h == null || skill < 0 || skill > 2 || !h.kit.skills.get(skill).active() ? 1 : Math.clamp(1 - h.cool / h.kit.skills.get(skill).cooldown(), 0f, 1f); }
    /** Starts the active skill now if it is ready, whatever the Echo would do by itself. */
    public static boolean use(Caster c, LivingEntity target) { Hand h = hand(c); return h != null && c.enabled(0) && h.cool <= 0 && !h.busy() && Moves.start(h, target); }
    public static void save(Caster c, CompoundTag t) { Hand h = hand(c); if (h != null) h.save(t); }
    public static void load(Caster c, CompoundTag t) { Hand h = hand(c); if (h != null) h.load(t); }
    /** It has left the world or changed its kit. */
    public static void gone(Caster c) { HANDS.remove(c.body().getUUID()); }

    // ---------------------------------------------------------------- what goes on for a while

    /** Something that goes on: false when it is over. */
    interface Work { boolean go(ServerLevel l, long t); }
    private static final Map<ServerLevel, List<Work>> WORKS = new WeakHashMap<>(); private static final int MOST = 600;
    static void work(ServerLevel l, Work w) { List<Work> a = WORKS.computeIfAbsent(l, k -> new ArrayList<>()); if (a.size() < MOST) a.add(w); }
    static void later(ServerLevel l, int ticks, Runnable r) { if (ticks <= 0) { r.run(); return; } long at = l.getGameTime() + ticks; work(l, (x, t) -> { if (t < at) return true; r.run(); return false; }); }
    public static int works(ServerLevel l) { return WORKS.getOrDefault(l, List.of()).size(); }
    /** Time spent since somebody last set it to 0, in nanoseconds. */
    public static long cost;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (e.getServer().tickRateManager().isFrozen()) return; long n = System.nanoTime();
        for (ServerLevel l : e.getServer().getAllLevels()) {
            List<Work> a = WORKS.get(l); if (a != null && !a.isEmpty()) { long t = l.getGameTime(); List<Work> run = new ArrayList<>(a); Set<Work> over = Collections.newSetFromMap(new IdentityHashMap<>());
                for (Work w : run) try { if (!w.go(l, t)) over.add(w); } catch (RuntimeException x) { over.add(w); com.raftime.endlessocean.isles.Isles.LOG.error("[Skills] An effect failed and was ended", x); }
                if (!over.isEmpty()) a.removeIf(over::contains); }
            Harm.tickAll(l);
        }
        // whoever forgot to say goodbye
        if (e.getServer().getTickCount() % 40 == 0) HANDS.values().removeIf(h -> h.body().isRemoved());
        cost += System.nanoTime() - n;
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { HANDS.clear(); WORKS.clear(); Harm.ALL.clear(); MENDED.clear(); Moves.SHOTS.clear(); }

    // ---------------------------------------------------------------- mending hulls

    private static final Map<UUID, float[]> MENDED = new HashMap<>(); static final float HULL = 200; static final int WINDOW = 400;
    /** Mends worn blocks, the worst first: at most 200 points in 20 seconds for one ship from all skills together. Missing blocks stay missing. */
    static float mend(ServerLevel l, Vessel v, float points) {
        if (v == null || v.sinking) return 0; long t = l.getGameTime(); float[] m = MENDED.get(v.id); if (m == null || t - m[0] >= WINDOW || t < m[0]) MENDED.put(v.id, m = new float[]{t, 0}); if (MENDED.size() > 64) MENDED.values().removeIf(x -> t - x[0] >= WINDOW);
        float left = Math.min(points, HULL - m[1]), all = left; for (Crew.Worn w : Crew.damaged(l, v)) { if (left <= 0) break; float n = Math.min(left, w.max() - w.hp()); if (n > 0 && ShipDurability.repair(l, w.pos(), n)) left -= n; }
        m[1] += all - left; return all - left;
    }
    static float torn(ServerLevel l, Vessel v) { float s = 0; if (v != null) for (Crew.Worn w : Crew.damaged(l, v)) s += w.max() - w.hp(); return s; }
}
