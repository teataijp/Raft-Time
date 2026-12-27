package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.*;

import java.util.*;

/** One Echo with its skills: what is ready, what it counts, and what its passive skills do. */
final class Hand {
    final Caster caster; final Kit kit;
    float cool; long busy, sheltered, hidden, away; int noting, notes; LivingEntity target; boolean again;
    private int counted; private final Map<Step, Integer> counts = new IdentityHashMap<>(); private final Map<Step, Long> pauses = new IdentityHashMap<>(); private final Map<Step, Float> grown = new IdentityHashMap<>(); private final Map<Step, Long> grownAt = new IdentityHashMap<>();
    final Map<Step, long[]> orbit = new IdentityHashMap<>();
    private final Set<UUID> met = new LinkedHashSet<>(); private final Set<String> kinds = new LinkedHashSet<>(); private UUID last; private int same;
    private Vec3 stood = Vec3.ZERO; private int still; int fight; private long fought = -1000; long struck = -1000; private long ran;
    /** What it does by itself and what it has picked up from another, with how much of it. */
    record Passive(int skill, Step step, float share) {} private final List<Passive> own = new ArrayList<>(); private List<Passive> all; private long copied = -1000;
    private long shownOrbit;

    Hand(Caster c, Kit k) { caster = c; kit = k; for (int i = 0; i < 3; i++) if (!k.skills.get(i).active()) for (Step s : k.skills.get(i).steps()) own.add(new Passive(i, s, 1)); all = own; }
    LivingEntity body() { return caster.body(); }
    ServerLevel level() { return (ServerLevel) body().level(); }
    int lvl() { return Math.clamp(caster.rank(), 1, Skills.TOP); }
    float attack() { return body().getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) body().getAttributeValue(Attributes.ATTACK_DAMAGE); }
    long now() { return level().getGameTime(); }
    Harm harm() { return Harm.of(body()); }
    boolean busy() { return busy > now(); }
    String key(int skill) { return kit.id + "." + skill; }
    List<Passive> passives(String block) { List<Passive> o = new ArrayList<>(2); for (Passive p : all) if (p.step.block.equals(block) && caster.enabled(p.skill)) o.add(p); return o; }
    boolean friend(Entity e) { return Sides.friend(body(), e); }
    boolean foe(Entity e) { return Sides.foe(body(), target, e); }
    List<LivingEntity> friends(double r) { return level().getEntitiesOfClass(LivingEntity.class, body().getBoundingBox().inflate(r), e -> e.distanceToSqr(body()) <= r * r && friend(e)); }
    List<LivingEntity> foes(Vec3 at, double r) { return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r + 1, Math.min(r, 5) + 1, r + 1), this::foe); }
    /** A value of its own, from skills that name no condition. */
    float trait(String k) { float s = 0; for (Passive p : passives("trait")) if (!p.step.has("when")) s += p.step.part("stats").num(k) * p.share; return s; }
    boolean leg(String what) { for (Passive p : passives("legs")) if (p.step.is("what", what)) return true; return false; }

    // ---------------------------------------------------------------- conditions

    private boolean dark() { ServerLevel l = level(); BlockPos p = body().blockPosition(); return night() || Ships.under(body()) == null && l.dimensionType().hasSkyLight() && l.getBrightness(LightLayer.SKY, p) < 4 && !l.canSeeSky(p); }
    private boolean night() { long t = level().getDayTime() % 24000; return level().dimensionType().hasSkyLight() && t >= 13000 && t < 23000; }
    boolean moving() { return still < 3; }
    /** Whether a condition of the data holds. other is the one struck or striking, where there is one. */
    boolean when(String w, LivingEntity other, String twin) {
        LivingEntity b = body(); return switch (w) {
            case "" -> true; case "still" -> still >= 10; case "still3" -> still >= 60; case "moving" -> moving(); case "night" -> night(); case "dark" -> dark();
            case "rain" -> level().isRaining(); case "gloom" -> night() || level().isRaining() || Moves.fog(b.position(), level()); case "wet" -> b.isInWaterOrRain() || level().isRaining() && Ships.under(b) != null; case "under" -> b.isUnderWater(); case "aboard" -> Ships.under(b) != null;
            case "early" -> fight > 0 && fight <= 100; case "early10" -> fight > 0 && fight <= 200; case "twin" -> twin(twin) != null;
            case "far10" -> other != null && other.distanceToSqr(b) > 100; case "air" -> !b.onGround() && !b.isInWater(); case "alone" -> foes(b.position(), 10).size() <= 1;
            case "first" -> other != null && !met.contains(other.getUUID()); case "known" -> other != null && kinds.contains(EntityType.getKey(other.getType()).toString());
            case "front" -> other != null && front(b, other.position()); default -> false; };
    }
    static boolean front(LivingEntity b, Vec3 from) { Vec3 d = from.subtract(b.position()), f = Vec3.directionFromRotation(0, b.yBodyRot); return d.x * f.x + d.z * f.z > 0; }
    Hand twin(String kit) { for (Hand h : Skills.HANDS.values()) if (h != this && h.kit.id.equals(kit) && h.body().level() == body().level() && h.body().isAlive() && h.body().distanceToSqr(body()) < 144 && friend(h.body())) return h; return null; }

    // ---------------------------------------------------------------- time

    void tick(LivingEntity target) {
        LivingEntity b = body(); long t = now(); this.target = target != null && target.isAlive() && !friend(target) ? target : null; Harm h = Harm.at(b);
        cool = Math.max(0, cool - 1 - (h == null ? 0 : h.stat("cooldown") / 100)); if (noting > 0) noting--;
        // on a ship only steps on the deck count as moving
        Spot s = Spot.under(b); if (s.at().distanceToSqr(stood) > 0.0025) still = 0; else still++; stood = s.at();
        if (this.target != null) { fight++; fought = t; } else if (t - fought > 100) fight = 0;
        if (busy > t && b instanceof Mob m) m.getNavigation().stop();
        legs(b); int beat = (int) ((t + b.getId()) % 10); if (beat == 0) auras(b, t); if ((t + b.getId()) % 20 == 5) second(b, t); if (away > t || hidden > t) b.fallDistance = 0;
        if (beat % 5 == 2 && cool <= 0 && busy <= t && caster.enabled(0) && (h == null || !h.stunned()) && Moves.wanted(this)) Moves.start(this, this.target);
    }
    private void legs(LivingEntity b) {
        for (Passive p : passives("legs")) switch (p.step.word("what")) {
            case "nofall" -> b.fallDistance = 0;
            case "glide" -> { b.fallDistance = 0; Vec3 d = b.getDeltaMovement(); if (!b.onGround() && !b.isInWater() && d.y < -0.14) b.setDeltaMovement(d.x, -0.14, d.z); }
            case "water" -> { if (b.isInWater() && !b.isUnderWater()) { Vec3 d = b.getDeltaMovement(); b.setDeltaMovement(d.x, Math.max(d.y, 0.12), d.z); b.setOnGround(true); } }
            default -> {} }
    }
    private void auras(LivingEntity b, long t) {
        if (t - copied > 100 && kit.skills.stream().anyMatch(s -> s.does("copy"))) { copied = t; all = copy(b); }
        Harm me = harm(); double most = 0; for (Passive p : all) if (p.step.block.equals("gift") && caster.enabled(p.skill)) most = Math.max(most, p.step.num("radius")); List<LivingEntity> near = most == 0 ? List.of() : friends(most), bad = null;
        for (Passive p : all) { if (!caster.enabled(p.skill)) continue; Step s = p.step; String k = key(p.skill) + s.word("on");
            switch (s.block) {
                case "trait" -> { if (!s.part("stats").empty() && when(s.word("when"), null, s.word("twin"))) me.gift(k, s.part("stats"), p.share, 15); }
                case "legs" -> { if (s.is("what", "climb")) me.gift(k + "l", CLIMB, 1, 15); if (s.has("jump")) me.gift(k + "l", s, 1, 15); if (s.is("what", "water")) me.gift(k + "l", s.has("slow") ? HALFWATER : WATER, 1, 15); }
                case "gift" -> { double r = s.num("radius"); String w = s.word("when"); Step g = s.part("stats");
                    if (s.is("on", "foe")) { if (bad == null) bad = foes(b.position(), 8); for (LivingEntity e : bad) if (e.distanceToSqr(b) <= r * r) { Harm x = Harm.of(e); for (String q : g.keys()) if (q.equals("ground")) x.gift(k, g, 1, 15); else x.handicap(q, k, g.num(q) * p.share, 15, 1); } }
                    else if (w.equals("behind") || when(w, null, "")) for (LivingEntity e : near) if ((e != b || s.num("self", 0) > 0) && e.distanceToSqr(b) <= r * r && (!w.equals("behind") || !front(b, e.position())) && (!w.equals("aboard") || Ships.under(e) != null)) { Harm.of(e).gift(k, g, p.share, 15); if (g.has("warm")) e.setTicksFrozen(0); }
                    if (target != null && t % 80 < 10 && near.size() > 1 && !s.is("on", "foe")) /* shown in a fight only, or a crew at work stands in crumbs of colour */ for (LivingEntity e : near) if (e != b && e.distanceToSqr(b) <= r * r) SkillNet.puff(level(), SkillNet.GIFT, kit.colours[1], e, null, 1, 20); }
                case "build" -> { if (!s.is("stat", "next") && !s.is("stat", "stamp")) build(p, t, me); }
                default -> {} } }
        int n = 0; for (Passive p : all) if (p.step.block.equals("orbit") && caster.enabled(p.skill)) { int left = 0; for (long back : charges(p.step)) if (back <= t) left++; if (t - shownOrbit >= 40 && left > 0) { SkillNet.orbit(this, p.step, left); n++; } } if (n > 0) shownOrbit = t;
    }
    private static Step stats(String k, float v) { var o = new com.google.gson.JsonObject(); o.addProperty(k, v); return new Step(o); }
    private static final Step CLIMB = stats("climb", 1), WATER = stats("wade", 1), HALFWATER = stats("none", 1); private final Map<String, Step> values = new HashMap<>();
    private void build(Passive p, long t, Harm me) {
        Step s = p.step; float v = grown.getOrDefault(s, 0f); long at = grownAt.getOrDefault(s, t);
        switch (s.word("by")) {
            case "run" -> { if (moving()) { ran += 10; if (ran >= 20) { ran = 0; v += s.num("step"); } } else { v = 0; ran = 0; } }
            case "fight" -> { if (fight > 0) { if (t - at >= s.ticks("every", 10)) { v += s.num("step"); at = t; } else if (!grownAt.containsKey(s)) at = t; } else if (t - fought > s.ticks("lost", 10)) { v = 0; at = t; } grownAt.put(s, at); }
            case "hit" -> { if (t - struck > s.ticks("lost", 5)) v = 0; }
            default -> {} }
        v = Math.min(v, s.num("most")); grown.put(s, v); float n = v; if (v > 0) me.gift(key(p.skill) + "b", values.computeIfAbsent(s.word("stat") + v, k -> stats(s.word("stat"), n)), 1, 15);
    }
    /** Numbers only, at half their size: what an ally near by does by itself. */
    private List<Passive> copy(LivingEntity b) {
        Hand near = null; for (Hand h : Skills.HANDS.values()) if (h != this && h.body().level() == b.level() && h.body().isAlive() && friend(h.body()) && h.body().distanceToSqr(b) < 256 && (near == null || h.body().distanceToSqr(b) < near.body().distanceToSqr(b)) && h.own.stream().anyMatch(Hand::lendable)) near = h;
        if (near == null) return own; List<Passive> o = new ArrayList<>(own); int from = -1; for (Passive p : near.own) if (lendable(p) && (from < 0 || p.skill == from)) { from = p.skill; o.add(new Passive(1, p.step, 0.5f)); } return o;
    }
    private static boolean lendable(Passive p) { return Set.of("gift", "ward", "edge").contains(p.step.block) || p.step.block.equals("trait") && p.step.part("stats").keys().stream().anyMatch(Set.of("haste", "speed", "ward", "attack")::contains); }

    private void second(LivingEntity b, long t) {
        for (Passive p : passives("care")) { Step s = p.step; if ((t / 20) % Math.max(1, Math.round(s.num("every", 1))) != 0 || !when(s.word("when"), null, "")) continue; double r = s.num("radius");
            for (LivingEntity e : r == 0 ? List.of(b) : friends(r)) if (e != b || s.num("self", s.is("what", "heal") || s.is("what", "armor") ? 1 : 0) > 0 || s.is("what", "air")) care(e, s, b); }
        for (Passive p : passives("orbit")) if (p.step.is("what", "hurt")) for (LivingEntity e : foes(b.position(), p.step.num("radius"))) if (e.distanceTo(b) <= p.step.num("radius") + e.getBbWidth() / 2) { hurt(e, attack() * p.step.part("hit").grown("dmg", lvl()) / 100, 0, false, true); SkillNet.puff(level(), SkillNet.HIT, kit.colours[1], e, null, 0.6f, 8); }
        for (Passive p : passives("rescue")) if (p.step.is("what", "water") && ready(p.step)) for (LivingEntity e : friends(p.step.num("radius"))) if (e != b && drowning(e) && haul(e)) { pause(p.step); break; }
        for (Passive p : passives("swap")) if (ready(p.step)) for (LivingEntity e : friends(p.step.num("radius"))) if (e != b && e.getHealth() < e.getMaxHealth() * p.step.num("below") / 100 && Moves.swap(this, e)) { pause(p.step); break; }
        for (Passive p : passives("answer")) if (p.step.is("when", "near3") && ready(p.step)) for (LivingEntity e : foes(b.position(), 3)) if (e.distanceTo(b) <= 3 + e.getBbWidth()) { hide(p.step.ticks("hide", 2)); pause(p.step); break; }
        for (Passive p : passives("answer")) if (p.step.is("when", "bump") && moving()) for (LivingEntity e : foes(b.position(), 1.2)) if (e.getBoundingBox().inflate(0.4).intersects(b.getBoundingBox())) aside(e, p.step.part("hit").num("shove"), b);
    }
    void aside(LivingEntity e, float by, LivingEntity b) { Vec3 f = Vec3.directionFromRotation(0, b.yBodyRot), side = new Vec3(-f.z, 0, f.x); if (e.position().subtract(b.position()).dot(side) < 0) side = side.reverse(); Harm.of(e).move(side.scale(by), 5); }
    private void care(LivingEntity e, Step s, LivingEntity b) {
        switch (s.word("what")) {
            case "air" -> { if (e.getAirSupply() < e.getMaxAirSupply()) { e.setAirSupply(e.getMaxAirSupply()); SkillNet.puff(level(), SkillNet.RISE, kit.colours[1], e, null, 0.6f, 20); } }
            case "heal" -> heal(e, s.num("amount"));
            case "sight" -> { if (e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false)); }
            case "armor" -> { for (ItemStack i : e.getArmorSlots()) if (i.isDamaged()) { i.setDamageValue(i.getDamageValue() - Math.round(s.num("amount", 1))); SkillNet.puff(level(), SkillNet.RISE, kit.colours[1], e, null, 0.5f, 14); break; } }
            default -> {} }
    }
    void heal(LivingEntity e, float n) { if (n <= 0 || e.getHealth() >= e.getMaxHealth()) return; e.heal(n); SkillNet.puff(level(), SkillNet.HEAL, kit.colours[1], e, null, 0.7f, 20); }
    private static boolean drowning(LivingEntity e) { if (e instanceof Player p && (p.getAbilities().flying || p.isFallFlying())) return false; return !e.isPassenger() && (e.isUnderWater() && e.getAirSupply() < e.getMaxAirSupply() / 3 || e.fallDistance > 6 && !e.onGround()); }
    private boolean haul(LivingEntity e) { Vec3 at = Moves.beside(this, 1.5); if (at == null) return false; SkillNet.line(level(), kit.colours[1], body(), e, 16); Moves.put(level(), e, at); if (e.getAirSupply() < e.getMaxAirSupply()) e.setAirSupply(e.getMaxAirSupply()); return true; }
    void hide(int ticks) { LivingEntity b = body(); hidden = now() + ticks; b.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false)); SkillNet.puff(level(), SkillNet.BURST, kit.colours[0], b, null, 1, 14); for (Mob m : level().getEntitiesOfClass(Mob.class, b.getBoundingBox().inflate(16))) if (m.getTarget() == b) m.setTarget(null); }
    boolean ready(Step s) { return pauses.getOrDefault(s, 0L) <= now(); }
    void pause(Step s) { pauses.put(s, now() + s.ticks("pause", 0)); }
    long[] charges(Step s) { return orbit.computeIfAbsent(s, k -> new long[Math.round(k.num("count", 1))]); }
    /** Uses up one of the things that circle it, if there is one. */
    boolean spend(Step s) { long[] c = charges(s); long t = now(); for (int i = 0; i < c.length; i++) if (c[i] <= t) { c[i] = t + s.ticks("back", 10); shownOrbit = 0; return true; } return false; }

    // ---------------------------------------------------------------- striking

    /** The blow that is being dealt right now, for the events it causes. */
    record Blow(Hand by, LivingEntity on, boolean basic, float ignore, boolean dot, boolean sure) {}
    static Blow blow;
    boolean hurt(LivingEntity e, float amount, float ignore, boolean basic, boolean dot) { return hurt(e, amount, ignore, basic, dot, false, false); }
    private boolean hurt(LivingEntity e, float amount, float ignore, boolean basic, boolean dot, boolean sure, boolean flying) {
        if (amount <= 0 || !e.isAlive() || !foe(e)) return false; Blow was = blow; blow = new Blow(this, e, basic, ignore, dot, sure); int still = e.invulnerableTime;
        // blows of several Echoes in one moment all count, and take nothing from what others deal. People keep their moment of grace
        if (!(e instanceof Player)) e.invulnerableTime = 0;
        try { DamageSource s = flying ? level().damageSources().mobProjectile(body(), body()) : level().damageSources().mobAttack(body()); return caster.hit(e, s, amount); } finally { blow = was; if (!(e instanceof Player)) e.invulnerableTime = still; }
    }
    /** Extra damage and ignored armour of its own skills against this one. */
    private float[] edge(LivingEntity e) {
        float more = 0, ignore = 0; for (Passive p : passives("edge")) { Step s = p.step; if (s.has("chance") && body().getRandom().nextFloat() * 100 >= s.num("chance") * p.share || !when(s.word("when"), e, "")) continue; more += s.num("percent") * p.share; ignore = Math.max(ignore, s.num("ignore") * p.share); if (s.has("speed")) harm().gift(key(p.skill) + "e", s, p.share, s.ticks("seconds", 5)); }
        return new float[]{more, ignore};
    }
    /** A hit with everything that belongs to it. percent is of the attack value; hit is what else it does; from is where it comes from. */
    boolean land(LivingEntity e, Step hit, float percent, boolean basic, Vec3 from, boolean sure, boolean flying) {
        if (!foe(e)) return false; boolean done = false; ServerLevel l = level();
        if (percent > 0) { float[] x = edge(e); float n = attack() * percent * (1 + x[0] / 100) / 100, stamp = stamped(e); boolean first = !met.contains(e.getUUID());
            done = hurt(e, n * (1 + stamp / 100), x[1], basic, false, sure, flying); if (!done) return false; fought = struck = now(); if (fight == 0) fight = 1;
            for (Passive p : passives("build")) if (p.step.is("by", "hit")) grown.merge(p.step, p.step.num("step"), (a, b) -> Math.min(p.step.num("most"), a + b));
            touches(e, n, first); meet(e); if (basic || x[0] > 0 || stamp > 0) SkillNet.puff(l, SkillNet.HIT, stamp > 0 ? kit.colours[1] : kit.colours[0], e, null, x[0] > 0 || stamp > 0 ? 1.2f : 0.7f, 10); }
        effects(e, hit, from); return done || percent <= 0;
    }
    private void meet(LivingEntity e) {
        met.add(e.getUUID()); if (met.size() > 64) { Iterator<UUID> i = met.iterator(); i.next(); i.remove(); }
        String k = EntityType.getKey(e.getType()).toString(); if (!e.isAlive() && passives("edge").stream().anyMatch(p -> p.step.is("when", "known"))) { kinds.add(k); if (kinds.size() > 40) { Iterator<String> i = kinds.iterator(); i.next(); i.remove(); } }
    }
    private float stamped(LivingEntity e) { for (Passive p : passives("build")) if (p.step.is("stat", "stamp")) { Harm h = Harm.of(e); String k = "stamp" + body().getId(); int n = h.count.merge(k, 1, Integer::sum); if (n >= p.step.num("most")) { h.count.put(k, 0); return p.step.num("power"); } SkillNet.puff(level(), SkillNet.MARK, kit.colours[1], e, null, 0.3f + n * 0.12f, 30); } return 0; }
    private void touches(LivingEntity e, float dealt, boolean first) {
        for (Passive p : passives("touch")) { Step s = p.step; if (s.has("chance") && body().getRandom().nextFloat() * 100 >= s.num("chance")) continue; if (s.has("echo")) { float n = dealt * s.num("echo") / 100; Skills.later(level(), 20, () -> { if (e.isAlive() && body().isAlive()) { hurt(e, n, 0, false, true); SkillNet.puff(level(), SkillNet.RING, kit.colours[0], e, null, 1, 12); } }); }
            Step h = s.part("hit"); if (!s.turn().isEmpty()) h = s.turn().get(counts.merge(s, 1, Integer::sum) % s.turn().size()); effects(e, h, body().position(), key(p.skill), Math.round(s.num("stacks", 1))); }
        for (Passive p : passives("mark")) if (!p.step.has("of") && (!p.step.is("when", "first") || first)) { Harm.of(e).mark(this, p.step.num("percent"), p.step.ticks("seconds", 1), Math.round(p.step.num("times"))); SkillNet.puff(level(), SkillNet.MARK, kit.colours[1], e, null, 0.7f, Math.min(60, p.step.ticks("seconds", 1))); }
    }
    void effects(LivingEntity e, Step h, Vec3 from) { effects(e, h, from, key(0), 1); }
    void effects(LivingEntity e, Step h, Vec3 from, String key, int stacks) {
        if (h.empty() || !e.isAlive()) return; Harm x = Harm.of(e); int lv = lvl(); Vec3 way = e.position().subtract(from).multiply(1, 0, 1); double far = way.length(); way = far < 0.05 ? Vec3.directionFromRotation(0, body().yBodyRot) : way.scale(1 / far);
        if (h.has("push")) x.move(way.scale(h.num("push")).add(0, 0.6, 0), Math.max(3, Math.round(h.num("push") * 1.6f))); if (h.has("pull")) { Vec3 to = body().position().subtract(e.position()).multiply(1, 0, 1); double d = Math.min(h.num("pull"), to.length() - 1.3); if (d > 0.1) x.move(to.normalize().scale(d), Math.max(3, (int) (d * 1.6))); }
        if (h.has("shove")) aside(e, h.num("shove"), body()); boolean deaf = h.has("noise") && Skills.hand(e) instanceof Hand o && o.trait("deaf") > 0;
        if (h.has("hold")) x.hold(this, Math.round(h.grown("hold", lv) * 20), false); if (h.has("stun") && !deaf) x.hold(this, h.ticks("stun", 0), true); if (h.has("freeze") && x.hold(this, h.ticks("freeze", 0), true)) e.setTicksFrozen(Math.max(e.getTicksFrozen(), 130)); if (h.has("slip") && x.hold(this, h.ticks("slip", 0), true)) { x.slipping = now() + 12; x.move(way.scale(1.5), 10); }
        if (h.has("lift")) x.lift(h.ticks("lift", 0)); if (h.has("slow")) x.handicap("slow", key, h.num("slow"), Math.round(h.second("slow", 2) * 20), stacks); if (h.has("weaken")) x.handicap("weaken", key, h.num("weaken"), Math.round(h.second("weaken", 2) * 20), stacks); if (h.has("expose")) x.handicap("expose", key, h.num("expose"), Math.round(h.second("expose", 2) * 20), stacks);
        if (h.has("burn") && !e.fireImmune()) e.igniteForSeconds(h.num("burn")); if (h.has("bleed")) x.wound(this, key, 1 + attack() * 0.1f, Math.round(h.num("bleed"))); if (h.has("sting")) x.wound(this, key, attack() * h.num("sting") / 100, Math.round(h.second("sting", 3)));
        if (h.has("blind")) x.blind(h.ticks("blind", 0)); if (h.has("taunt")) x.taunt(body(), h.ticks("taunt", 0)); if (h.has("reveal")) x.reveal(h.ticks("reveal", 0)); if (h.has("self_heal")) heal(body(), h.num("self_heal"));
    }

    // ---------------------------------------------------------------- the basic attack

    boolean ranged() { return !kit.basic.is("kind", "melee"); }
    double reach() { return kit.basic.num("range", 0) > 0 ? kit.basic.num("range") : 1.9 + trait("reach"); }
    boolean strike(LivingEntity e) {
        long t = now(); Harm me = Harm.at(body()); if (busy > t || me != null && me.stunned() || !foe(e)) return false; LivingEntity b = body(); double gap = b.distanceTo(e) - e.getBbWidth() / 2; float power = 100, twice = 0, ignore = 0; int shot = 0, jump = 0; List<Step> extra = new ArrayList<>(); boolean sure = false;
        // a cane that shoots may reach where the hand does not
        for (Passive p : passives("nth")) if (p.step.has("shot") && (counts.getOrDefault(p.step, 0) + 1) % (int) p.step.num("every") == 0) shot = (int) p.step.num("shot"); if (gap > Math.max(reach(), shot) + 0.4) return false;
        same = e.getUUID().equals(last) ? same + 1 : 1; last = e.getUUID(); counted++;
        for (Passive p : passives("nth")) { Step s = p.step; boolean now = s.has("chance") ? b.getRandom().nextFloat() * 100 < s.num("chance") : s.has("same") ? same % (int) s.num("every") == 0 : counts.merge(s, 1, Integer::sum) % (int) s.num("every") == 0; if (!now) continue;
            if (s.has("power")) power *= s.num("power") / 100; if (s.has("more")) power *= 1 + s.num("more") / 100; if (s.has("twice")) twice = s.num("twice"); if (s.has("jump")) jump = (int) s.num("jump"); if (s.has("sure")) sure = true; if (s.has("hit")) extra.add(s.part("hit")); if (s.has("mine")) Moves.mine(this, e, s); if (s.has("gust")) Moves.gust(this, s.num("gust")); }
        for (Passive p : passives("build")) if (p.step.is("by", "patience")) { float m = Math.min(p.step.num("most"), (t - Math.max(struck, t - 400)) / 20 * p.step.num("step")); power *= 1 + m / 100; if (m > 30) SkillNet.puff(level(), SkillNet.BURST, kit.colours[1], b, null, 0.6f + m / 100, 12); }
        // every other hit that is worth sixty for each hand
        float each = twice == 60 ? power * 0.6f : power; int blows = twice > 0 ? 2 : 1; float second = twice == 60 ? each : power * twice / 100; b.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getEyePosition()); b.yBodyRot = b.getYHeadRot();
        if (shot > 0 || ranged() && !kit.basic.is("kind", "wave")) { Moves.shoot(this, e, each, extra, sure, jump, shot); if (blows > 1) { float n = second; Skills.later(level(), 4, () -> { if (e.isAlive()) Moves.shoot(this, e, n, List.of(), false, 0, 0); }); } }
        else if (kit.basic.is("kind", "wave")) { Vec3 d = e.position().subtract(b.position()).multiply(1, 0, 1).normalize(); SkillNet.fan(this, d, kit.basic.num("range")); for (LivingEntity x : foes(b.position(), kit.basic.num("range"))) { Vec3 q = x.position().subtract(b.position()); if (x == e || q.length() <= kit.basic.num("range") + 0.5 && q.multiply(1, 0, 1).normalize().dot(d) > 0.85) blow(x, each, extra, sure); } }
        else { SkillNet.swing(this, e, trait("reach") + 2); blow(e, each, extra, sure); if (blows > 1) { float n = second; Skills.later(level(), 4, () -> { if (e.isAlive() && b.isAlive()) { SkillNet.swing(this, e, 2.4f); blow(e, n, List.of(), false); } }); }
            float sweep = trait("sweep"); if (sweep > 0) { for (LivingEntity x : foes(b.position(), sweep)) if (x != e && x.distanceTo(b) <= sweep + x.getBbWidth() / 2 && front(b, x.position())) blow(x, each, List.of(), false); }
            else if (trait("second") > 0) { Vec3 d = e.position().subtract(b.position()).multiply(1, 0, 1).normalize(); LivingEntity two = null; for (LivingEntity x : foes(b.position(), reach() + 2)) { Vec3 q = x.position().subtract(b.position()); double a = q.dot(d); if (x != e && a > 0 && a < reach() + 1.5 && q.subtract(d.scale(a)).length() < 1.1 && (two == null || x.distanceToSqr(b) < two.distanceToSqr(b))) two = x; } if (two != null) blow(two, each, List.of(), false); } }
        caster.act(ranged() ? kit.basic.is("kind", "toss") ? "throw" : "aim" : "swing", 10); return true;
    }
    void blow(LivingEntity e, float percent, List<Step> extra, boolean sure) { if (land(e, Step.NONE, percent, true, body().position(), sure, false)) for (Step h : extra) effects(e, h, body().position()); }

    // ---------------------------------------------------------------- what others do

    /** Whether it lets this attack through. */
    boolean takes(DamageSource s, LivingEntity by, float amount, boolean flying) {
        long t = now(); LivingEntity b = body(); if (sheltered > t || away > t) { SkillNet.puff(level(), SkillNet.BLOCK, kit.colours[1], b, null, 1, 10); return false; } if (blow != null && blow.sure && blow.on == b) return true;
        for (Passive p : passives("guard")) { Step g = p.step; String what = g.word("what"), how = g.word("how"); boolean magic = s.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO) || s.is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM);
            if (by == null && !flying || !ready(g) || what.equals("missile") && !flying || what.equals("magic") && !magic || what.equals("front") && (by == null || !front(b, s.getSourcePosition() == null ? by.position() : s.getSourcePosition())) || g.has("chance") && b.getRandom().nextFloat() * 100 >= g.num("chance")) continue;
            if (g.has("pause")) pause(g); SkillNet.puff(level(), how.equals("pass") || how.equals("dodge") ? SkillNet.GHOST : SkillNet.BLOCK, kit.colours[1], b, null, 1, 12);
            if (how.equals("turn") && s.getDirectEntity() instanceof Projectile q) { q.setDeltaMovement(q.getDeltaMovement().scale(-0.8)); q.setOwner(b); q.hurtMarked = true; }
            if (by != null && foe(by)) { if (g.has("answer") && by.distanceTo(b) < 9) { SkillNet.swing(this, by, 4); hurt(by, attack() * g.num("answer") / 100, 0, false, true); } if (how.equals("return")) { SkillNet.line(level(), kit.colours[1], b, by, 10); hurt(by, amount * g.num("part") / 100, 0, false, true); } } return false; }
        for (Passive p : passives("orbit")) if (p.step.is("what", "missile") && flying && spend(p.step)) { SkillNet.puff(level(), SkillNet.BLOCK, kit.colours[0], b, null, 1.2f, 12); return false; } return true;
    }
    /** What its own shell leaves of a blow, as a factor. */
    float ward(DamageSource s, LivingEntity by) {
        float f = 1; for (Passive p : passives("ward")) { Step w = p.step; String of = w.word("of"); if (!when(w.word("when"), by, "")) continue; if (of.equals("front") && (by == null || !front(body(), by.position())) || of.equals("fire") && !s.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || of.equals("blast") && !s.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) continue; f -= w.num("percent") * p.share / 100; }
        return Math.max(0.2f, f);
    }
    /** After somebody was hurt near it; me: it was itself. */
    void answers(LivingEntity victim, LivingEntity by, float amount, boolean near) {
        boolean me = victim == body(); for (Passive p : passives("answer")) { Step a = p.step; String w = a.word("when"); if (w.equals("near3") || w.equals("bump") || !me && !a.is("of", "allies") || !me && victim.distanceToSqr(body()) > a.num("radius") * a.num("radius") || !ready(a) || w.equals("melee") && !near || !foe(by)) continue;
            if (a.has("pause")) pause(a); if (a.has("hop")) { Moves.hop(this, by, a.num("hop")); continue; } if (a.has("back")) hurt(by, amount * a.num("back") / 100, 0, false, true); Step h = a.part("hit"); if (h.has("dmg")) hurt(by, attack() * h.grown("dmg", lvl()) / 100, 0, false, true); effects(by, h, body().position(), key(p.skill), 1); SkillNet.line(level(), kit.colours[1], victim, by, 8); }
    }
    /** Something of theirs has fallen; me: by its own hand. */
    void killed(LivingEntity dead, boolean me) {
        if (me) meet(dead); for (Passive p : passives("kill")) { Step k = p.step; if (k.is("of", "ally") ? body().distanceTo(dead) > k.num("radius") : !me) continue;
            if (k.has("cooldown")) { cool = Math.max(0, cool - k.ticks("cooldown", 1)); SkillNet.puff(level(), SkillNet.RISE, kit.colours[1], body(), null, 0.7f, 16); }
            if (k.has("hide") && ready(k)) { pause(k); hide(k.ticks("hide", 3)); }
            if (k.has("haste")) { float v = now() - grownAt.getOrDefault(k, -1000L) > k.ticks("seconds", 10) ? 0 : grown.getOrDefault(k, 0f); v = Math.min(k.num("haste") * k.num("most"), v + k.num("haste")); grown.put(k, v); grownAt.put(k, now()); harm().gift(key(p.skill) + "k" + Math.round(v), stats("haste", k.num("haste")), 1, k.ticks("seconds", 10)); } }
    }

    // ---------------------------------------------------------------- memory

    void save(CompoundTag t) { t.putFloat("cool", cool); if (!kinds.isEmpty()) { ListTag l = new ListTag(); for (String k : kinds) l.add(StringTag.valueOf(k)); t.put("kinds", l); } }
    void load(CompoundTag t) { cool = Math.clamp(t.getFloat("cool"), 0, 1200); kinds.clear(); ListTag l = t.getList("kinds", Tag.TAG_STRING); for (int i = 0; i < Math.min(40, l.size()); i++) kinds.add(l.getString(i)); }
}
