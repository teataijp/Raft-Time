package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.crew.Volley;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.Holder;
import net.minecraft.server.level.*;
import net.minecraft.util.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.*;

/** The active building blocks. Every place and way is kept in the measure of the ground the Echo stands on, so that all of it sails along. */
final class Moves {
    private Moves() {}

    /** One use of a skill. dir is flat and as long as one block, in the measure of the ground. */
    static final class Use {
        final Hand h; final Kit.Skill s; final Spot from; Vec3 dir, end; final LivingEntity foe; final ServerLevel l; final List<Vec3> strikes = new ArrayList<>(); final List<Integer> ids = new ArrayList<>(); float more = 1;
        Use(Hand h, Kit.Skill s, LivingEntity foe) {
            this.h = h; this.s = s; this.foe = foe; l = h.level(); from = Spot.under(h.body()); Vec3 d = foe == null ? Vec3.ZERO : from.local(l, foe.position()).subtract(from.at()).multiply(1, 0, 1);
            if (d.lengthSqr() < 0.01) d = from.wayIn(l, Vec3.directionFromRotation(0, h.body().yBodyRot)).multiply(1, 0, 1); dir = d.normalize(); end = foe == null ? from.at().add(dir.scale(4)) : from.local(l, foe.position());
        }
        Vec3 world(Vec3 local) { return from.to(local).world(l); }
        Vec3 at(LivingEntity e) { return from.local(l, e.position()); }
        /** Along the way and beside it. */
        double along(Vec3 p, Vec3 o) { return (p.x - o.x) * dir.x + (p.z - o.z) * dir.z; } double beside(Vec3 p, Vec3 o) { return (p.x - o.x) * -dir.z + (p.z - o.z) * dir.x; }
        /** Hits with a part of the data: its damage and everything else in it. */
        boolean hit(LivingEntity e, Step hit, Vec3 origin) { return hit(e, hit, origin, 1); }
        boolean hit(LivingEntity e, Step hit, Vec3 origin, float share) { if (ids.size() < 24 && !ids.contains(e.getId())) ids.add(e.getId()); return h.land(e, hit, hit.grown("dmg", h.lvl()) * more * share, false, world(origin), false, false); }
        List<LivingEntity> foes(Vec3 o, double r) { List<LivingEntity> a = h.foes(world(o), r); a.removeIf(e -> { Vec3 p = at(e); return flat(p, o) > r + e.getBbWidth() / 2 || p.y - o.y > 4 || p.y + e.getBbHeight() < o.y - 2.5; }); return a; }
    }
    static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    // ---------------------------------------------------------------- whether and how to begin

    static boolean wanted(Hand h) {
        Kit.Skill s = h.kit.skills.get(0); LivingEntity b = h.body(), e = h.target; boolean near = e != null && b.distanceTo(e) <= s.reach() + e.getBbWidth() / 2; if (b.isPassenger()) return false;
        return switch (s.use()) {
            case "hurt" -> { Vessel v = s.steps().stream().anyMatch(x -> x.has("hull")) ? Fleet.under(b) : null; if (v != null && Skills.torn(h.level(), v) > 60) yield true; float r = 0; for (Step x : s.steps()) r = Math.max(r, x.num("radius")); for (LivingEntity f : h.friends(r)) if (f.getHealth() < f.getMaxHealth() * 0.7f && (!s.does("rewind") || Harm.at(f) != null && Harm.at(f).lost(80) > f.getMaxHealth() * 0.2f)) yield true; yield false; }
            case "fight" -> e != null && b.distanceTo(e) < 12;
            case "wall" -> { Vessel v = Fleet.under(b); yield v != null ? Skills.torn(h.level(), v) > 40 : e != null && b.distanceTo(e) < 14 && b.distanceTo(e) > 3; }
            default -> near && b.hasLineOfSight(e); };
    }
    static boolean start(Hand h, LivingEntity foe) {
        Kit.Skill s = h.kit.skills.get(0); if (foe == null && s.use().equals("foe")) return false; Use u = new Use(h, s, foe); LivingEntity b = h.body(); h.cool = s.cooldown(); face(h, u);
        Hand twin = null; for (Step x : s.steps()) if (x.has("twin")) twin = h.twin(x.word("twin")); if (twin != null) { u.more = 1.5f; if (twin.cool <= 0 && !twin.busy() && twin.caster.enabled(0) && foe != null) { twin.cool = twin.kit.skills.get(0).cooldown(); Use o = new Use(twin, twin.kit.skills.get(0), foe); o.more = 1.5f; face(twin, o); begin(o); } }
        begin(u); return true;
    }
    private static void face(Hand h, Use u) { Vec3 d = u.from.way(u.l, u.dir); float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)); LivingEntity b = h.body(); b.setYRot(yaw); b.setYHeadRot(yaw); b.yBodyRot = yaw; }
    private static void begin(Use u) {
        // a word in the sky is only for friends
        for (Step k : u.s.look()) if (k.is("s", "word")) for (LivingEntity e : u.h.friends(60)) if (e instanceof Player) u.ids.add(e.getId());
        // the places that shots and bombs will hit are drawn by lot now, so that everybody sees the same
        for (Step s : u.s.steps()) if (s.block.equals("rain")) { int n = Math.round(s.num("count", 1)); float r = s.num("spread"); Vec3 c = s.is("on", "near") ? u.from.at() : u.end; List<LivingEntity> seek = s.has("seek") ? u.foes(c, r + 1) : List.of(); for (int i = 0; i < n; i++) { if (!seek.isEmpty()) { u.strikes.add(u.at(seek.get(i % seek.size())).add(u.l.random.nextDouble() * 0.8 - 0.4, 0, u.l.random.nextDouble() * 0.8 - 0.4)); continue; } double a = (i + u.l.random.nextDouble() * 0.6) * Math.PI * 2 / n, q = r * (n == 1 ? 0 : Math.sqrt(u.l.random.nextDouble())); u.strikes.add(c.add(Math.cos(a) * q, 0, Math.sin(a) * q)); } }
        for (Step s : u.s.steps()) if (s.num("at") == 0) run(u, s);
        int longest = 10; for (Step s : u.s.steps()) longest = Math.max(longest, s.ticks("at", 0) + 6); u.h.busy = Math.max(u.h.busy, u.h.now() + Math.min(longest, 60)); u.h.caster.act(u.s.act(), Math.min(longest + 6, 60)); SkillNet.cast(u);
        for (Step s : u.s.steps()) if (s.num("at") > 0) Skills.later(u.l, s.ticks("at", 0), () -> { if (u.h.body().isAlive() && !u.h.body().isRemoved()) run(u, s); });
    }

    // ---------------------------------------------------------------- the blocks

    private static void run(Use u, Step s) {
        Hand h = u.h; ServerLevel l = u.l; Step hit = s.part("hit"), ally = s.part("ally"); long t0 = l.getGameTime(); LivingEntity b = h.body();
        switch (s.block) {
            case "stance" -> { int n = s.ticks("seconds", 1); h.busy = Math.max(h.busy, t0 + n); if (s.is("kind", "guard")) h.sheltered = t0 + n; if (s.is("kind", "away")) rise(u, n, s.num("high", 6)); }
            case "wave" -> { double len = s.num("length"), wide = s.num("width") / 2, v = s.num("speed") / 20; Set<LivingEntity> done = new HashSet<>(); Skills.work(l, (x, t) -> { double f = (t - t0 + 1) * v; for (LivingEntity e : u.foes(u.from.at().add(u.dir.scale(len / 2)), len / 2 + wide)) { Vec3 p = u.at(e); double a = u.along(p, u.from.at()); if (a > -0.5 && a <= f + 0.5 && a <= len + 0.5 && Math.abs(u.beside(p, u.from.at())) <= wide + e.getBbWidth() / 2 && done.add(e)) u.hit(e, hit, u.from.at()); } return f < len; }); }
            case "line" -> { double len = s.num("length"), wide = s.num("width") / 2; Vec3 o = place(u); for (LivingEntity e : u.foes(o.add(u.dir.scale(len / 2)), len / 2 + wide)) if (strip(u, u.at(e), o, len, wide + e.getBbWidth() / 2)) u.hit(e, hit, o); if (!ally.empty()) for (LivingEntity e : h.friends(len + 1)) if (e != b && strip(u, u.at(e), o, len, wide + 0.4)) help(u, e, ally); }
            case "cone" -> { double len = s.num("length"), cos = Math.cos(Math.toRadians(s.num("angle") / 2)); Vec3 o = place(u); int n = 0; for (LivingEntity e : u.foes(o, len)) if (fan(u, u.at(e), o, cos, e.getBbWidth()) && u.hit(e, hit, o)) n++; Step each = s.part("each"); if (each.has("absorb") && n > 0) h.harm().shell(Math.min(n, s.num("most", 5)) * each.num("absorb"), each.ticks("seconds", 6)); if (!ally.empty()) for (LivingEntity e : h.friends(len)) if (e != b && fan(u, u.at(e), o, cos, 0.6)) help(u, e, ally); }
            case "ring" -> { int beats = Math.round(s.num("beats", 1)); double r = s.num("radius"); int most = Math.round(s.num("most", 99)); Vec3 fixed = s.is("on", "foe") ? u.end : null; Runnable one = () -> { Vec3 o = fixed != null ? fixed : place(u).add(u.dir.scale(s.num("ahead"))); List<LivingEntity> a = u.foes(o, r); a.sort(Comparator.comparingDouble(e -> e == u.foe ? -1 : e.distanceToSqr(u.world(o)))); if (a.size() > most) a = a.subList(0, most); for (LivingEntity e : a) u.hit(e, hit, o); };
                one.run(); for (int k = 1; k < beats; k++) Skills.later(l, k * s.ticks("every", 1), () -> { if (b.isAlive()) one.run(); }); if (!s.part("last").empty()) Skills.later(l, (beats - 1) * s.ticks("every", 1), () -> { for (LivingEntity e : u.foes(place(u), r)) h.effects(e, s.part("last"), b.position()); }); }
            case "shot" -> aimed(u, s, hit);
            case "rain" -> { int n = u.strikes.size(); double burst = s.num("burst", 1.5f); float share = s.has("whole") ? 1f / n : 1; Vec3 c = s.is("on", "near") ? u.from.at() : u.end; for (int k = 0; k < n; k++) { Vec3 p = u.strikes.get(k); int i = k; Skills.later(l, s.ticks("delay", 0) + k * s.ticks("every", 0), () -> { Set<LivingEntity> all = new LinkedHashSet<>(u.foes(p, burst)); if (s.has("whole")) all.addAll(u.foes(c, s.num("spread"))); for (LivingEntity e : all) u.hit(e, hit, p, share); }); } }
            case "chain" -> { LivingEntity e = u.foe; Set<LivingEntity> done = new LinkedHashSet<>(); for (int k = 0; k <= s.num("jumps") && e != null; k++) { done.add(e); LivingEntity at = e; e = null; for (LivingEntity x : h.foes(at.position(), s.num("hop"))) if (!done.contains(x) && x.distanceTo(at) <= s.num("hop") && (e == null || x.distanceToSqr(at) < e.distanceToSqr(at))) e = x; } for (LivingEntity x : done) { u.hit(x, hit, u.from.at()); } }
            case "swarm" -> swarm(u, s, hit);
            case "dash" -> dash(u, s, hit);
            case "leap" -> leap(u, s, hit);
            case "drag" -> drag(u, s, hit);
            case "zone" -> zone(u, s);
            case "wall" -> { if (s.has("ashore") && Ships.under(b) != null) break; wall(u, s, hit); }
            case "rally" -> { int secs = Math.round(s.grown("seconds", h.lvl()) * 20); for (LivingEntity e : s.num("radius") == 0 ? List.<LivingEntity>of() : h.friends(s.num("radius"))) { float heal = s.grown("heal", h.lvl()); int over = Math.round(s.num("over")); if (heal > 0) for (int k = 0; k < Math.max(1, over); k++) Skills.later(l, k * 20, () -> { if (e.isAlive()) h.heal(e, heal / Math.max(1, over)); }); if (!s.part("stats").empty()) Harm.of(e).gift(h.key(0), s.part("stats"), 1, secs); u.ids.add(e.getId()); }
                if (s.has("hull")) Skills.mend(l, Fleet.under(b), s.grown("hull", h.lvl())); }
            case "rewind" -> { for (LivingEntity e : h.friends(s.num("radius"))) { Harm x = Harm.at(e); u.ids.add(e.getId()); if (x != null) { h.heal(e, x.lost(s.ticks("seconds", 4)) * s.num("percent") / 100); x.forget(); } } }
            case "gather" -> { h.noting = s.ticks("seconds", 6); h.notes = 0; Skills.later(l, h.noting, () -> { LivingEntity e = h.target != null ? h.target : u.foe; int n = Math.min(h.notes, Math.round(s.num("most"))); h.notes = 0; if (!b.isAlive()) return; for (int k = 0; k < n; k++) Skills.later(l, k * 2, () -> { if (e != null && e.isAlive() && b.isAlive() && e.level() == l) { SkillNet.line(l, h.kit.colours[1], b, e, 8); u.hit(e, hit, u.from.at()); SkillNet.puff(l, SkillNet.BURST, h.kit.colours[1], e, null, 0.8f, 10); } }); }); }
            case "guns" -> { if (u.foe != null) Volley.fire(l, Fleet.under(b), b, u.foe, s.num("range"), 4); }
            default -> {} }
    }
    /** Where the Echo is now, on the ground on which the skill began. */
    private static Vec3 place(Use u) { return u.at(u.h.body()); }
    private static boolean strip(Use u, Vec3 p, Vec3 o, double len, double wide) { double a = u.along(p, o); return a > -0.4 && a <= len + 0.4 && Math.abs(u.beside(p, o)) <= wide; }
    private static boolean fan(Use u, Vec3 p, Vec3 o, double cos, double wide) { double d = flat(p, o); return d < 1.2 || u.along(p, o) / d >= cos - Math.min(0.3, wide / 2 / d); }
    private static void help(Use u, LivingEntity e, Step a) {
        if (a.has("heal")) u.h.heal(e, a.grown("heal", u.h.lvl())); if (!a.part("stats").empty()) Harm.of(e).gift(u.h.key(0), a.part("stats"), 1, a.has("seconds") ? Math.round(a.grown("seconds", u.h.lvl()) * 20) : 15);
        if (a.has("cleanse")) for (Holder<MobEffect> x : e.getActiveEffects().stream().map(MobEffectInstance::getEffect).filter(x -> x.value().getCategory() == MobEffectCategory.HARMFUL).toList()) e.removeEffect(x);
    }

    /** One straight shot along the line to whoever it aims at now. */
    private static void aimed(Use u, Step s, Step hit) {
        Hand h = u.h; ServerLevel l = u.l; Vec3 a = h.body().getEyePosition(), d = u.foe != null && u.foe.isAlive() ? u.foe.getBoundingBox().getCenter().subtract(a).normalize() : u.from.way(l, u.dir); double range = s.num("range"), wide = s.num("width") / 2; Vec3 b = stop(l, h.body(), a, a.add(d.scale(range))); List<LivingEntity> in = new ArrayList<>();
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(wide + 0.5), h::foe)) if (e.getBoundingBox().inflate(wide).clip(a, b).isPresent() || e.getBoundingBox().inflate(wide).contains(a)) in.add(e); in.sort(Comparator.comparingDouble(e -> e.distanceToSqr(a))); u.end = u.from.local(l, b);
        if (in.isEmpty()) return; if (s.has("pierce")) { for (LivingEntity e : in) u.hit(e, hit, u.from.at()); return; } LivingEntity e = in.get(0); u.end = u.at(e); double burst = s.num("burst"); if (burst == 0) { u.hit(e, hit, u.from.at()); return; } Set<LivingEntity> all = new LinkedHashSet<>(List.of(e)); all.addAll(u.foes(u.end, burst)); for (LivingEntity x : all) u.hit(x, hit, u.end);
    }
    /** How far a straight line goes before it meets a block, of the world or of a ship. */
    static Vec3 stop(ServerLevel l, Entity e, Vec3 a, Vec3 b) { BlockHitResult r = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e == null ? CollisionContext.empty() : CollisionContext.of(e))); return r.getType() == HitResult.Type.MISS ? b : Sable.HELPER.projectOutOfSubLevel(l, r.getLocation()); }

    private static void swarm(Use u, Step s, Step hit) {
        int n = Math.round(s.num("count")), all = s.ticks("seconds", 5), every = Math.max(1, all / n), few = Math.round(s.num("targets", 99)); double r = s.num("radius"); int[] left = {n}, turn = {0}; List<LivingEntity> chosen = new ArrayList<>(); long t0 = u.l.getGameTime();
        Skills.work(u.l, (l, t) -> { if (left[0] <= 0 || t - t0 > all || !u.h.body().isAlive()) return false; if ((t - t0) % every != every - 1) return true; Vec3 o = s.has("line") || s.has("drift") ? u.from.at() : place(u); List<LivingEntity> a = u.foes(o, r); if (few < 99) { chosen.removeIf(e -> !a.contains(e)); for (LivingEntity e : a) if (chosen.size() < few && !chosen.contains(e)) chosen.add(e); a.retainAll(chosen); }
            if (a.isEmpty()) return true; LivingEntity e = a.get(turn[0]++ % a.size()); left[0]--; u.hit(e, hit, o); SkillNet.puff(l, SkillNet.HIT, u.h.kit.colours[0], e, null, 0.7f, 10); return true; });
    }

    // ---------------------------------------------------------------- moving the Echo itself

    /** Puts somebody at a place, standing. */
    static void put(ServerLevel l, LivingEntity e, Vec3 at) { if (e instanceof ServerPlayer p) { p.teleportTo(at.x, at.y + 0.05, at.z); p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true; p.resetFallDistance(); } else set(e, at); }
    private static void set(LivingEntity e, Vec3 at) { e.moveTo(at.x, at.y + 0.02, at.z, e.getYRot(), e.getXRot()); e.setDeltaMovement(Vec3.ZERO); e.fallDistance = 0; e.hasImpulse = true; }
    /** The way over the ground, half a block a step, up and down single steps, until a wall, the rail or an edge, with room for the whole body. */
    private static List<Vec3> way(ServerLevel l, Spot from, Vec3 dir, double len, double wide) {
        List<Vec3> w = new ArrayList<>(); w.add(from.at()); double y = from.at().y; for (double d = 0.5; d <= len + 0.01; d += 0.5) { Vec3 f = Spot.foot(l, from.at().x + dir.x * d, y, from.at().z + dir.z * d, 1, 3); if (f == null || Spot.foot(l, from.at().x + dir.x * (d + wide), f.y, from.at().z + dir.z * (d + wide), 1, 3) == null) break; y = f.y; w.add(f); } return w;
    }
    private static void dash(Use u, Step s, Step hit) {
        Hand h = u.h; LivingEntity b = h.body(); Spot from = Spot.under(b); Vec3 d = s.has("side") ? new Vec3(-u.dir.z, 0, u.dir.x) : u.dir; double len = s.num("length"); if (s.has("through") && u.foe != null) len = Math.max(len, Math.min(len + 2, flat(u.at(u.foe), from.at()) + 1.6));
        List<Vec3> w = way(u.l, from, d, len, b.getBbWidth() / 2 + 0.1); if (s.has("side")) { List<Vec3> o = way(u.l, from, d.reverse(), len, b.getBbWidth() / 2 + 0.1); if (o.size() > w.size()) { w = o; d = d.reverse(); } } List<Vec3> path = w; int hits = Math.round(s.num("hits", 1)), ticks = s.has("blink") ? 1 : Math.max(4, Math.max(hits * 2, (int) Math.ceil(path.size() / 3.0))); double full = len; Vec3 way = d; long t0 = u.l.getGameTime();
        h.busy = Math.max(h.busy, t0 + ticks + 2); if (s.has("safe")) h.sheltered = t0 + ticks + 2; Map<LivingEntity, Integer> done = new HashMap<>(); Set<LivingEntity> met = new HashSet<>();
        Skills.work(u.l, (l, t) -> { int k = (int) Math.min(ticks, t - t0 + 1); if (!b.isAlive()) return false; Vec3 at = path.get(Math.min(path.size() - 1, (int) Math.round((path.size() - 1) * k / (double) ticks))); set(b, from.to(at).world(l)); if (hit.empty()) return k < ticks;
            // the blow goes the whole way, even where the rail holds the Echo itself back
            double f = full * k / ticks; for (LivingEntity e : u.foes(from.at().add(way.scale(full / 2)), full / 2 + 1.5)) { Vec3 p = u.at(e); double a = (p.x - from.at().x) * way.x + (p.z - from.at().z) * way.z, side = Math.abs((p.x - from.at().x) * -way.z + (p.z - from.at().z) * way.x); boolean close = u.s.reach() < 6 && s.has("side") && flat(p, from.at()) < 4; if ((side > 1.3 + e.getBbWidth() / 2 || a < -0.8 || a > f + 0.8) && !close) continue; met.add(e); if (done.merge(e, 1, Integer::sum) <= hits) u.hit(e, hit, from.at().add(way.scale(-1))); }
            if (k < ticks) return true; int[] rest = {1}; for (LivingEntity e : met) for (int q = done.get(e); q < hits; q++) Skills.later(l, rest[0]++, () -> { if (e.isAlive() && b.isAlive()) u.hit(e, hit, from.at()); }); if (s.has("again") && met.size() >= s.num("again") && !h.again) { h.again = true; h.cool = 0; } else h.again = false; return false; });
    }
    private static void leap(Use u, Step s, Step hit) {
        Hand h = u.h; LivingEntity b = h.body(); Spot from = Spot.under(b); Vec3 goal = u.end, land = null; for (int k = 0; k < 9 && land == null; k++) { double a = Math.atan2(-u.dir.z, -u.dir.x) + (k + 1) / 2 * (k % 2 == 0 ? 0.7 : -0.7), r = u.foe == null ? 0 : 0.9 + u.foe.getBbWidth() / 2; land = Spot.foot(u.l, goal.x + Math.cos(a) * r, goal.y, goal.z + Math.sin(a) * r, 1, 3); } Vec3 to = land == null ? from.at() : land; double far = flat(to, from.at()), high = s.num("high", 4); int ticks = s.has("plumb") ? 20 : (int) Math.max(10, 8 + far * 0.6); long t0 = u.l.getGameTime(); h.busy = Math.max(h.busy, t0 + ticks + 3); u.end = to;
        Skills.work(u.l, (l, t) -> { double k = Math.min(1, (t - t0 + 1) / (double) ticks); if (!b.isAlive()) return false; Vec3 p = s.has("plumb") ? k < 0.6 ? from.at().lerp(to, k / 0.6).add(0, high * Math.sin(k / 0.6 * Math.PI / 2), 0) : to.add(0, high * (1 - (k - 0.6) / 0.4), 0) : from.at().lerp(to, k).add(0, high * 4 * k * (1 - k), 0); set(b, from.to(p).world(l)); if (k < 1) return true;
            Set<LivingEntity> all = new LinkedHashSet<>(u.foes(to, s.num("burst", 2) + 0.5)); for (LivingEntity e : all) u.hit(e, hit, to); return false; });
    }
    private static void rise(Use u, int ticks, double high) { LivingEntity b = u.h.body(); Spot from = Spot.under(b); long t0 = u.l.getGameTime(); u.h.away = t0 + ticks + 2; Skills.work(u.l, (l, t) -> { double k = Math.min(1, (t - t0 + 1) / (double) ticks); if (!b.isAlive()) return false; set(b, from.to(from.at().add(0, high * Math.min(1, Math.min(k, 1 - k) * 4), 0)).world(l)); return k < 1; }); }
    /** Back, away from whoever struck. */
    static void hop(Hand h, LivingEntity by, float far) { LivingEntity b = h.body(); Spot from = Spot.under(b); Vec3 d = from.at().subtract(from.local(h.level(), by.position())).multiply(1, 0, 1); if (d.lengthSqr() < 0.01) return; List<Vec3> w = way(h.level(), from, d.normalize(), far, b.getBbWidth() / 2 + 0.1); if (w.size() < 3) return; Vec3 to = w.get(w.size() - 1); long t0 = h.now(); h.busy = Math.max(h.busy, t0 + 9); Skills.work(h.level(), (l, t) -> { double k = Math.min(1, (t - t0 + 1) / 8.0); if (!b.isAlive()) return false; set(b, from.to(from.at().lerp(to, k).add(0, 5 * k * (1 - k), 0)).world(l)); return k < 1; }); }
    /** Firm ground with room next to the Echo, in the world. */
    static Vec3 beside(Hand h, double r) { Spot s = Spot.under(h.body()); for (int k = 0; k < 8; k++) { double a = k * Math.PI / 4; Vec3 f = Spot.foot(h.level(), s.at().x + Math.cos(a) * r, s.at().y, s.at().z + Math.sin(a) * r, 1, 1); if (f != null) return s.to(f).world(h.level()); } return null; }
    static boolean swap(Hand h, LivingEntity e) {
        LivingEntity b = h.body(); if (e.isPassenger() || b.isPassenger() || h.busy() || e instanceof Player p && (p.getAbilities().flying || p.isFallFlying()) || Ships.under(e) == null && !e.onGround() || h.foes(e.position(), 6).isEmpty()) return false;
        Spot x = Spot.under(b), y = Spot.under(e); if (Spot.foot(h.level(), x.at().x, x.at().y, x.at().z, 0, 1) == null || Spot.foot(h.level(), y.at().x, y.at().y, y.at().z, 0, 1) == null) return false; Vec3 p = b.position(), q = e.position(); SkillNet.line(h.level(), h.kit.colours[1], b, e, 16); set(b, q); put(h.level(), e, p); return true;
    }

    // ---------------------------------------------------------------- moving others, and places that stay

    private static boolean metal(LivingEntity e) { for (ItemStack i : e.getArmorSlots()) if (i.getItem() instanceof ArmorItem a && !a.getMaterial().is(ArmorMaterials.LEATHER) && !a.getMaterial().is(ArmorMaterials.TURTLE) && !a.getMaterial().is(ArmorMaterials.DIAMOND)) return true; return false; }
    private static void drag(Use u, Step s, Step hit) {
        Vec3 o = place(u); double r = s.num("radius"), far = s.num("distance"); int ticks = Math.max(3, s.ticks("seconds", 1)), n = 0; boolean mid = s.is("to", "middle"), edge = s.is("to", "edge"); List<LivingEntity> a = u.foes(mid ? o.add(u.dir.scale(r / 2)) : o, mid ? r + 2 : r); a.sort(Comparator.comparingDouble(e -> e == u.foe ? -1 : e.distanceToSqr(u.h.body())));
        for (LivingEntity e : a) { Vec3 p = u.at(e), way; if (mid) { double side = u.beside(p, o), al = u.along(p, o); if (al < -0.5 || al > r + 0.5 || Math.abs(side) > r + 0.5) continue; way = new Vec3(u.dir.z, 0, -u.dir.x).scale(side - Math.signum(side) * Math.min(Math.abs(side), 0.5)); } else { Vec3 to = edge ? o.add(u.dir.scale(far)).subtract(p) : o.subtract(p); to = to.multiply(1, 0, 1); double d = to.length(); double go = edge ? d : Math.min(far, d - 1.6); if (go <= 0.05 && hit.empty()) continue; way = d < 0.01 ? Vec3.ZERO : to.scale(Math.max(0, go) / d); }
            if (n++ >= s.num("most", 99)) break; u.ids.add(e.getId()); if (!hit.empty()) u.hit(e, hit, o); int q = s.has("metal") && metal(e) ? ticks / 2 : ticks; Harm.of(e).move(u.from.way(u.l, way), q); }
    }
    /** Places of fog, for whoever is stronger in it. */
    private static final List<Object[]> FOG = new ArrayList<>();
    static boolean fog(Vec3 at, ServerLevel l) { FOG.removeIf(f -> f[0] != l || (long) f[2] < l.getGameTime()); for (Object[] f : FOG) if (((Vec3) f[1]).distanceToSqr(at) < 49) return true; return false; }
    private static void zone(Use u, Step s) {
        Hand h = u.h; int all = s.ticks("seconds", 5), every = Math.max(1, s.ticks("every", 1)); double r = s.num("radius"); Vec3 at = s.is("on", "foe") || s.is("on", "end") ? u.end : place(u), start = place(u); String shape = s.word("shape"); long t0 = u.l.getGameTime(); Step foe = s.part("foe"), ally = s.part("ally"), edge = s.part("line"), step = s.part("step"), first = s.part("first"); Map<UUID, Object[]> seen = new HashMap<>();
        if (s.has("fog")) FOG.add(new Object[]{u.l, u.world(at), t0 + all});
        Skills.work(u.l, (l, t) -> {
            if (t - t0 > all) return false; if (t == t0) return true; if ((t - t0) % every != 0 && step.empty() && edge.empty()) return true; Vec3 o = s.has("follow") ? place(u) : at; boolean beat = (t - t0) % every == 0; double wide = shape.equals("line") ? r : r * (shape.equals("square") ? 1.42 : 1) + (edge.empty() ? 0 : 2);
            for (LivingEntity e : u.foes(shape.equals("line") ? start.add(u.dir.scale(r / 2)) : o, shape.equals("line") ? r / 2 + 1 : wide)) { Vec3 p = u.at(e); boolean in = switch (shape) { case "line" -> strip(u, p, start, r, 0.9 + e.getBbWidth() / 2); case "square" -> Math.max(Math.abs(p.x - o.x), Math.abs(p.z - o.z)) <= r; default -> flat(p, o) <= r; };
                Object[] was = seen.get(e.getUUID()); if (was == null) seen.put(e.getUUID(), was = new Object[]{0, in, p, true});
                if (in && (boolean) was[3] && !first.empty()) h.effects(e, first, u.world(o)); if (in) was[3] = false;
                if (!edge.empty() && (boolean) was[1] != in && (int) was[0] < s.num("most", 99)) { was[0] = (int) was[0] + 1; u.hit(e, edge, o); }
                // one more square of the board
                if (!step.empty() && in) { Vec3 q = (Vec3) was[2]; if (((int) Math.floor(q.x) != (int) Math.floor(p.x) || (int) Math.floor(q.z) != (int) Math.floor(p.z)) && (int) was[0] < s.num("most", 99)) { was[0] = (int) was[0] + 1; u.hit(e, step, e.position()); } was[2] = p; }
                was[1] = in; if (in && beat && !foe.empty()) { if (foe.has("dmg")) h.land(e, Step.NONE, foe.grown("dmg", h.lvl()), false, e.position(), false, false); h.effects(e, foe, u.world(o)); } }
            if (beat && !ally.empty()) for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(u.world(o), u.world(o)).inflate(r, 4, r), h::friend)) if (flat(u.at(e), o) <= r) help(u, e, ally); if (beat && s.has("follow") && s.part("foe").has("short")) for (LivingEntity e : u.foes(o, r + 8)) Harm.of(e).gift("short", foe, 1, every + 5);
            return true; });
    }
    private static void wall(Use u, Step s, Step hit) {
        Hand h = u.h; Vec3 o = place(u); double half = s.num("width") / 2, high = s.num("high"), bow = 2.6; boolean bent = s.has("bent"), people = s.has("people"); int all = s.ticks("seconds", 5); long t0 = u.l.getGameTime(); Vec3 mid = bent ? o : o.add(u.dir.scale(2));
        if (!hit.empty()) for (LivingEntity e : u.foes(o, bow + 1)) if (u.along(u.at(e), o) > 0) u.hit(e, hit, o);
        Skills.work(u.l, (l, t) -> { if (t - t0 > all) return false; Vec3 w = u.world(mid);
            for (Projectile q : l.getEntitiesOfClass(Projectile.class, new AABB(w, w).inflate(half + 4, high + 1, half + 4), q -> !(q.getOwner() instanceof LivingEntity x && h.friend(x)) && !q.onGround())) { Vec3 p = u.from.local(l, q.position()), n = u.from.local(l, q.position().add(q.getDeltaMovement())); if (crosses(u, p, n, mid, half, high, bent, bow)) { q.setDeltaMovement(0, -0.1, 0); q.hurtMarked = true; SkillNet.puff(l, SkillNet.HIT, h.kit.colours[1], null, u.from.to(p), 0.8f, 8); } }
            for (Shot x : SHOTS) if (x.l == l && !h.friend(x.h.body()) && crosses(u, u.from.local(l, x.at), u.from.local(l, x.at.add(x.v)), mid, half, high, bent, bow)) x.stopped = true;
            if (people) for (LivingEntity e : u.foes(mid, half + 1)) { Vec3 p = u.at(e); double a = u.along(p, mid); if (Harm.big(e) || Math.abs(u.beside(p, mid)) > half || Math.abs(a) > 0.7 + e.getBbWidth() / 2) continue; Vec3 out = u.from.way(l, u.dir).scale(a >= 0 ? 0.25 : -0.25); e.setDeltaMovement(out.x, Math.min(0, e.getDeltaMovement().y), out.z); e.hurtMarked = true; } return true; });
    }
    private static boolean crosses(Use u, Vec3 p, Vec3 n, Vec3 mid, double half, double high, boolean bent, double bow) { if (p.y < mid.y - 1 || p.y > mid.y + high) return false; if (bent) return flat(p, mid) >= bow - 0.3 && flat(n, mid) <= bow + 0.4 && u.along(p, mid) > -0.3; double a = u.along(p, mid), b = u.along(n, mid); return Math.abs(u.beside(p, mid)) <= half && (a >= -0.3 && b <= 0.3 || a <= 0.3 && b >= -0.3); }

    // ---------------------------------------------------------------- shots of the basic attack

    static final List<Shot> SHOTS = new ArrayList<>(); private static int next;
    /** A shot that exists only as numbers: the server moves it and the clients draw it. */
    static final class Shot { Hand h; ServerLevel l; Vec3 at, v; double g, range, gone; float percent; List<Step> extra; boolean sure, back, turned, stopped; int jump, id, age; LivingEntity goal; final Set<UUID> hit = new HashSet<>(); }
    static void shoot(Hand h, LivingEntity e, float percent, List<Step> extra, boolean sure, int jump, int cane) {
        LivingEntity b = h.body(); Step k = h.kit.basic; if (h.noting > 0) h.notes++; boolean toss = k.is("kind", "toss") && cane == 0; double speed = cane > 0 ? 2.6 : k.num("speed", 1.5f), range = Math.max(cane, k.num("range", 8)); Vec3 a = b.getEyePosition().add(0, -0.25, 0), to = e.getBoundingBox().getCenter(); double t = Math.max(2, to.distanceTo(a) / speed); Vec3 lead = e.getDeltaMovement().multiply(1, 0, 1).scale(Math.min(t, 12) * (h.moving() && h.trait("steady_aim") == 0 && !toss ? 0.4 : 0.8)); Harm x = Harm.at(b); if (x != null) speed *= 1 + x.stat("missile_speed") / 100;
        Shot s = new Shot(); s.h = h; s.l = h.level(); s.at = a; s.goal = e; s.g = toss ? 0.05 : 0; to = to.add(lead); t = Math.max(2, to.distanceTo(a) / speed); s.v = to.subtract(a).scale(1 / t).add(0, s.g * (t + 1) / 2, 0); s.range = range + 3; s.percent = percent; s.extra = extra; s.sure = sure; s.jump = jump; fly(s);
    }
    private static void fly(Shot s) { s.id = ++next; s.age = 0; SHOTS.add(s); SkillNet.fly(s); Skills.work(s.l, (l, t) -> { boolean on = step(s, l); if (!on) SHOTS.remove(s); return on; }); }
    private static boolean step(Shot s, ServerLevel l) {
        LivingEntity b = s.h.body(); if (!b.isAlive() || b.level() != l || s.stopped || ++s.age > 80) { SkillNet.end(s, false); return false; } Vec3 a = s.at; if (s.back) s.v = b.getEyePosition().add(0, -0.4, 0).subtract(a).normalize().scale(s.v.length()); else if (s.sure && s.goal.isAlive()) s.v = s.goal.getBoundingBox().getCenter().subtract(a).normalize().scale(s.v.length()); Vec3 n = a.add(s.v), stop = s.back ? n : stop(l, b, a, n); LivingEntity e = null; double best = 1e9;
        for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, stop).inflate(1), x -> !s.hit.contains(x.getUUID()) && s.h.foe(x))) { AABB q = x.getBoundingBox().inflate(0.3); double d = q.contains(a) ? 0 : q.clip(a, stop).map(p -> p.distanceToSqr(a)).orElse(1e9); if (d < best) { best = d; e = x; } }
        if (e != null) { s.hit.add(e.getUUID()); Vec3 from = a.subtract(s.v); if (s.h.land(e, Step.NONE, s.percent, true, from, s.sure, true)) for (Step x : s.extra) s.h.effects(e, x, from); LivingEntity on = e; float back = s.h.trait("comes_back"); if (s.back || s.sure && s.goal != e) { s.at = n; return true; }
            if (s.jump > 0) { LivingEntity two = null; for (LivingEntity x : s.h.foes(e.position(), s.jump)) if (x != on && x.distanceTo(on) <= s.jump && (two == null || x.distanceToSqr(on) < two.distanceToSqr(on))) two = x; if (two != null) { Shot o = new Shot(); o.h = s.h; o.l = l; o.at = e.getBoundingBox().getCenter(); o.goal = two; o.v = two.getBoundingBox().getCenter().subtract(o.at).normalize().scale(1.6); o.range = s.jump + 2; o.percent = s.percent; o.extra = List.of(); o.hit.add(e.getUUID()); fly(o); } }
            SkillNet.end(s, true); if (back > 0) turn(s, stop, back); return false; }
        s.gone += s.v.length(); s.at = stop; if (s.back && stop.distanceToSqr(b.getEyePosition()) < 2) { SkillNet.end(s, false); return false; }
        if (stop != n || s.gone > s.range && !s.back) { SkillNet.end(s, true); float back = s.h.trait("comes_back"); Vec3 at = stop.subtract(s.v.normalize().scale(0.3)); if (back > 0) turn(s, at, back); else if (s.h.trait("returns") > 0 && !s.turned && s.goal.isAlive()) { Shot o = new Shot(); o.h = s.h; o.l = l; o.at = at; o.goal = s.goal; o.turned = true; o.v = s.goal.getBoundingBox().getCenter().subtract(at).normalize().scale(s.v.length()); o.range = s.range * 2; o.percent = s.percent; o.extra = s.extra; fly(o); }
            else if (s.h.trait("lamps") > 0) SkillNet.puff(l, SkillNet.LAMP, s.h.kit.colours[1], null, Spot.under(b).on(l, at), 1, 400); return false; }
        s.v = s.v.add(0, -s.g, 0); return true;
    }
    private static void turn(Shot s, Vec3 at, float percent) { Shot o = new Shot(); o.h = s.h; o.l = s.l; o.at = at; o.goal = s.goal; o.back = true; o.v = s.v.normalize().scale(-1.4); o.range = 60; o.percent = s.percent * percent / 100; o.extra = List.of(); fly(o); }

    /** A small mine where the throw came down, for whoever comes next. */
    static void mine(Hand h, LivingEntity e, Step s) {
        Spot at = Spot.under(e); long t0 = h.now(); SkillNet.puff(h.level(), SkillNet.MINE, h.kit.colours[0], null, at, 1, 300); Skills.work(h.level(), (l, t) -> { if (t - t0 > 300 || !h.body().isAlive()) return false; if (t - t0 < 20 || t % 3 != 0) return true; Vec3 w = at.world(l); boolean near = false; for (LivingEntity x : h.foes(w, 1.3)) near |= x.position().distanceTo(w) < 1.3 + x.getBbWidth() / 2; if (!near) return true;
            for (LivingEntity x : h.foes(w, 2.2)) if (x.position().distanceTo(w) < 2.2 + x.getBbWidth() / 2) h.hurt(x, h.attack() * s.grown("mine", h.lvl()) / 100, 0, false, true); SkillNet.puff(l, SkillNet.BURST, h.kit.colours[1], null, at, 1.4f, 16); return false; });
    }
    /** Blows arrows and small enemies away. */
    static void gust(Hand h, float r) { LivingEntity b = h.body(); SkillNet.puff(h.level(), SkillNet.RING, h.kit.colours[0], b, null, r, 12); for (Projectile q : h.level().getEntitiesOfClass(Projectile.class, b.getBoundingBox().inflate(r), q -> !(q.getOwner() instanceof LivingEntity x && h.friend(x)))) { q.setDeltaMovement(q.position().subtract(b.position()).normalize().scale(0.8)); q.hurtMarked = true; } for (LivingEntity e : h.foes(b.position(), r)) if (e.getMaxHealth() <= 40 && e.distanceTo(b) <= r + 1) { Vec3 d = e.position().subtract(b.position()).multiply(1, 0, 1).normalize(); Harm.of(e).move(d.scale(r).add(0, 0.6, 0), 5); } }
}
