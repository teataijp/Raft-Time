package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.boss.Encounter;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.*;

/**
 * Everything skills have done to one creature that has not worn off: gifts of friends, slowness, holds, wounds. Kept only while there is
 * something, and nothing of it is saved with the creature: attributes are changed with transient modifiers.
 */
final class Harm {
    static final Map<UUID, Harm> ALL = new HashMap<>();
    /** Null when nothing is known of it. */
    static Harm at(Entity e) { return ALL.isEmpty() ? null : ALL.get(e.getUUID()); }
    static Harm of(LivingEntity e) { Harm h = ALL.get(e.getUUID()); if (h == null || h.who != e) { if (h != null) h.who = e; else ALL.put(e.getUUID(), h = new Harm(e)); h.dirty = true; } h.seen = e.level().getGameTime(); return h; }

    LivingEntity who; private boolean dirty; private long seen;
    private Harm(LivingEntity e) { who = e; }
    private long now() { return who.level().getGameTime(); }
    /** Too big to be held, thrown or dragged. */
    static boolean big(LivingEntity e) { return e.getMaxHealth() > 150 && !(e instanceof Player) || Encounter.isBoss(e) || e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES); }

    // ---------------------------------------------------------------- values, good and bad, each from its source

    private static final class Value { Step stats; float each, factor; int n; long until; }
    private final Map<String, Value> gifts = new HashMap<>(); private final Map<String, Map<String, Value>> bad = new HashMap<>(); private final Map<String, Float> sums = new HashMap<>();
    /** The most that gifts together may give, in percent. */
    private static final Map<String, Float> CAP = Map.of("attack", 40f, "haste", 40f, "speed", 30f, "ward", 50f, "damage", 40f, "missile_ward", 60f, "blast_ward", 60f, "cold_ward", 60f, "cooldown", 30f, "missile_speed", 30f);
    /** The same skill counts once, however many have it. */
    void gift(String from, Step stats, float factor, int ticks) { Value v = gifts.get(from); if (v == null) { gifts.put(from, v = new Value()); dirty = true; } if (v.stats != stats || v.factor < factor) { v.stats = stats; v.factor = factor; dirty = true; } v.until = Math.max(v.until, now() + ticks); }
    float stat(String k) {
        if (gifts.isEmpty()) return 0; Float f = sums.get(k); if (f != null) return f; float s = 0; long t = now(); for (Value v : gifts.values()) if (v.until > t && v.stats.has(k)) s += v.stats.num(k) * v.factor;
        s = Math.min(s, CAP.getOrDefault(k, Float.MAX_VALUE)); sums.put(k, s); return s;
    }
    /** A handicap of so many percent; with stacks each further time adds to it. */
    void handicap(String kind, String from, float percent, int ticks, int stacks) {
        if (kind.equals("slow")) { if (big(who)) percent /= 2; if (Skills.hand(who) instanceof Hand x && x.trait("sure") > 0) return; }
        Value v = bad.computeIfAbsent(kind, k -> new HashMap<>()).computeIfAbsent(from, k -> new Value()); if (v.until <= now()) v.n = 0; v.each = percent; v.n = Math.min(Math.max(1, stacks), v.n + 1); v.until = now() + ticks; dirty = true;
    }
    float handicap(String kind) {
        Map<String, Value> m = bad.get(kind); if (m == null) return 0; float s = 0, best = 0; long t = now(); for (Value v : m.values()) if (v.until > t) { s += v.each * v.n; best = Math.max(best, v.each * v.n); }
        return kind.equals("slow") ? Math.min(80, best) : Math.min(50, s);
    }

    // ---------------------------------------------------------------- holds

    long held, stunned, free, lifted, blind, taunted, slipping; private double liftTo; LivingEntity taunter;
    private Hand holder; private long since;
    /** False when it is too big or was held lately: after a hold nobody is held again for twice its length. A held one may still strike, a stunned one may not. */
    boolean hold(Hand by, int ticks, boolean stun) {
        long t = now(); if (big(who) || ticks <= 0) return false; if (Skills.hand(who) instanceof Hand h && stun && h.trait("stunned") > 0) ticks = Math.round(ticks * (1 - h.trait("stunned") / 100));
        if (t < free && (held <= t || holder != by)) return false; if (held <= t) { since = t; holder = by; }
        held = Math.max(held, t + ticks); if (stun) stunned = Math.max(stunned, t + ticks); free = held + 2 * (held - since); dirty = true; return true;
    }
    boolean stunned() { return stunned > now(); }
    boolean held() { return held > now(); }
    void lift(int ticks) { if (!big(who)) { lifted = now() + ticks; liftTo = who.getY() + 2.6; } }
    void blind(int ticks) { if (big(who)) return; blind = now() + ticks; if (who instanceof Player) who.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks + 20)); }
    void taunt(LivingEntity by, int ticks) { taunted = now() + ticks; taunter = by; if (who instanceof Mob m && Sides.foe(by, m, m)) m.setTarget(by); }
    void reveal(int ticks) { who.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false)); }

    /** Moves it along for a moment by so much altogether. */
    private Vec3 way; private int wayLeft;
    boolean move(Vec3 all, int ticks) {
        if (big(who) || stat("steady") > 0 || who.isPassenger()) return false; double k = 1 - Mth.clamp(who.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1); if (k <= 0.01 || all.lengthSqr() < 1e-4) return false;
        way = all.scale(k / ticks); wayLeft = ticks; return true;
    }

    // ---------------------------------------------------------------- wounds that go on, and marks

    private static final class Wound { Hand by; String from; float each; long until; int left; }
    private final List<Wound> wounds = new ArrayList<>();
    /** So much damage every second for so many seconds. */
    void wound(Hand by, String from, float each, int seconds) { for (Wound w : wounds) if (w.from.equals(from)) { w.left = seconds; w.each = Math.max(w.each, each); return; } if (wounds.size() > 8) return; Wound w = new Wound(); w.by = by; w.from = from; w.each = each; w.left = seconds; w.until = now() + 20; wounds.add(w); }
    private static final class Mark { Hand by; float percent; long until; int times; }
    private final List<Mark> marks = new ArrayList<>();
    void mark(Hand by, float percent, int ticks, int times) { Mark m = null; for (Mark x : marks) if (x.by.kit == by.kit && x.percent == percent) m = x; if (m == null) { if (marks.size() > 8) return; marks.add(m = new Mark()); } m.by = by; m.percent = percent; m.until = now() + ticks; m.times = times; }
    /** What marks of others add to a blow by this one, in percent. */
    float marked(LivingEntity by) { if (marks.isEmpty()) return 0; float s = 0; long t = now(); for (Iterator<Mark> i = marks.iterator(); i.hasNext(); ) { Mark m = i.next(); if (m.until <= t) { i.remove(); continue; } if (m.by.body() == by || !Sides.friend(m.by.body(), by)) continue; s += m.percent; if (m.times > 0 && --m.times == 0) i.remove(); } return Math.min(50, s); }
    /** Hits by the same one, for skills that count them. */
    final Map<String, Integer> count = new HashMap<>();

    /** Health lost lately, as pairs of time and amount, for Rewind. */
    private final ArrayDeque<float[]> lost = new ArrayDeque<>(); private long start;
    void lose(float a) { if (lost.isEmpty()) start = now(); lost.add(new float[]{now() - start, a}); while (lost.size() > 24) lost.poll(); }
    float lost(int ticks) { float s = 0, t = now() - start; for (float[] f : lost) if (f[0] >= t - ticks) s += f[1]; return s; }
    void forget() { lost.clear(); }
    /** Every tenth blow of a tired one fails. */
    private float weary; boolean fails() { weary += handicap("tired") / 100; if (weary < 1) return false; weary--; return true; }
    long extra; float extraHearts;
    /** Hearts on top for a while. */
    void shell(float points, int ticks) { extraHearts = Math.max(extraHearts, points); extra = now() + ticks; attribute(Attributes.MAX_ABSORPTION, "shell", extraHearts, AttributeModifier.Operation.ADD_VALUE); who.setAbsorptionAmount(Math.max(who.getAbsorptionAmount(), points)); }

    // ---------------------------------------------------------------- time

    /** Once a tick. False when nothing is left. */
    boolean tick(long t) {
        if (who.isRemoved() || !who.isAlive()) { if (!who.isRemoved()) clear(); return false; }
        boolean mob = who instanceof Mob;
        if (held > t && mob) { ((Mob) who).getNavigation().stop(); if (lifted <= t && slipping <= t && wayLeft == 0) { Vec3 d = who.getDeltaMovement(); who.setDeltaMovement(0, who.isNoGravity() || who.isInWater() ? 0 : Math.min(d.y, 0), 0); } }
        if (lifted > t) { double up = Mth.clamp((liftTo - who.getY()) * 0.25, -0.1, 0.45); who.setDeltaMovement(0, up + (who.isNoGravity() ? 0 : 0.08), 0); who.fallDistance = 0; who.hurtMarked = true; }
        if (wayLeft > 0) { wayLeft--; Vec3 d = who.getDeltaMovement(); who.setDeltaMovement(way.x, Math.abs(way.y) > 0.01 ? way.y : d.y, way.z); who.hurtMarked = true; who.fallDistance = 0; }
        if (blind > t && mob) { ((Mob) who).setTarget(null); ((Mob) who).getNavigation().stop(); }
        if (stat("ground") > 0 && !who.onGround() && !who.isInWater()) { Vec3 d = who.getDeltaMovement(); if (d.y > -0.35) { who.setDeltaMovement(d.x, -0.35, d.z); who.hurtMarked = true; } }
        for (int i = wounds.size() - 1; i >= 0; i--) { Wound w = wounds.get(i); if (t < w.until) continue; w.until = t + 20; if (w.left-- > 0) w.by.hurt(who, w.each, 0, false, true); if (w.left <= 0) wounds.remove(w); if (!who.isAlive()) return true; }
        if ((t + who.getId()) % 10 == 0) { if (taunted > t && mob && taunter != null && taunter.isAlive()) ((Mob) who).setTarget(taunter); if (who instanceof Player p) Larder.tick(p, this); dirty = true; }
        if (extra > 0 && t > extra) { extra = 0; extraHearts = 0; attribute(Attributes.MAX_ABSORPTION, "shell", 0, AttributeModifier.Operation.ADD_VALUE); }
        if (dirty) refresh(t);
        if (!gifts.isEmpty() || !wounds.isEmpty() || !marks.isEmpty() || !bad.isEmpty() || Math.max(Math.max(free, lifted), Math.max(blind, Math.max(taunted, extra))) > t || wayLeft > 0) seen = t;
        if (!lost.isEmpty() && t - start - lost.peekLast()[0] < 100) seen = t; if (t - seen < (count.isEmpty() ? 20 : 400)) return true; clear(); return false;
    }
    private void refresh(long t) {
        dirty = false; gifts.values().removeIf(v -> v.until <= t); sums.clear(); bad.values().removeIf(m -> { m.values().removeIf(v -> v.until <= t); return m.isEmpty(); });
        boolean still = held > t; var mul = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL; var add = AttributeModifier.Operation.ADD_VALUE;
        attribute(Attributes.MOVEMENT_SPEED, "slow", still ? -1 : -handicap("slow") / 100, mul); attribute(Attributes.JUMP_STRENGTH, "held", still ? -1 : 0, mul);
        attribute(Attributes.MOVEMENT_SPEED, "speed", stat("speed") / 100, mul); attribute(Attributes.ATTACK_DAMAGE, "attack", stat("attack") / 100, mul); attribute(Attributes.ATTACK_SPEED, "haste", stat("haste") / 100, mul);
        attribute(Attributes.KNOCKBACK_RESISTANCE, "steady", stat("steady") > 0 ? 1 : 0, add); attribute(Attributes.ARMOR, "armor", stat("armor"), add); attribute(Attributes.WATER_MOVEMENT_EFFICIENCY, "wade", stat("wade") > 0 ? 1 : 0, add);
        attribute(NeoForgeMod.SWIM_SPEED, "swim", stat("swim") / 100, mul); attribute(Attributes.STEP_HEIGHT, "climb", stat("climb") > 0 ? 1.5 : 0, add); attribute(Attributes.JUMP_STRENGTH, "jump", Math.sqrt(1 + stat("jump") / 100) - 1, mul);
    }
    private void attribute(Holder<Attribute> a, String name, double v, AttributeModifier.Operation op) {
        AttributeInstance i = who.getAttribute(a); if (i == null) return; ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "skill_" + name); AttributeModifier m = i.getModifier(id);
        if (Math.abs(v) < 1e-6) { if (m != null) i.removeModifier(id); } else if (m == null || Math.abs(m.amount() - v) > 1e-6) i.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
    }
    private void clear() { gifts.clear(); bad.clear(); held = 0; refresh(Long.MAX_VALUE); if (extraHearts > 0) attribute(Attributes.MAX_ABSORPTION, "shell", 0, AttributeModifier.Operation.ADD_VALUE); }
    static void tickAll(net.minecraft.server.level.ServerLevel l) { if (ALL.isEmpty()) return; long t = l.getGameTime(); for (Harm h : List.copyOf(ALL.values())) if (h.who.level() == l && !h.tick(t)) ALL.remove(h.who.getUUID(), h); else if (h.who.isRemoved()) ALL.remove(h.who.getUUID(), h); }
}
