package com.raftime.endlessocean.skill;

import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.test.ShipTest;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Runs every one of the 180 skills on a floor high above the sea, with a wolf as the Echo, and measures what comes of it; then a deck, and
 * twelve at once. Enabled with -Dendlessocean.skilltest=true. Only the skill under test is switched on. It lives here to see the inner values.
 */
public final class SkillTest {
    private SkillTest() {}
    private static int checks, failed, wait = 60, left; private static boolean built; private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer alice;
    private record Case(String name, int ticks, Runnable setup, Runnable each, Runnable check) {}
    private static final ArrayDeque<Case> CASES = new ArrayDeque<>(); private static Case now; private static final int Y = 170, L = 10; private static final Vec3 O = new Vec3(0.5, Y, 0.5);
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    /** The Echo of the test. */
    static final class Stand implements Caster {
        final Mob m; final String kit; int level = L, only; LivingEntity target; String did = ""; Stand(Mob m, String kit, int only) { this.m = m; this.kit = kit; this.only = only; }
        public LivingEntity body() { return m; } public String kit() { return kit; } public int rank() { return level; } public LivingEntity master() { return alice; } public void act(String move, int ticks) { did += move + " "; } public boolean enabled(int s) { return only == 3 || s == only; }
    }
    private static final List<Stand> STANDS = new ArrayList<>(); private static final List<Mob> MOBS = new ArrayList<>(); private static Stand me, two; private static Mob foe, foe2, ally, sheep, folk; private static int tick;
    /** Damage by the Echo on each, blow by blow, and that on friends and bystanders. */
    private static final Map<Entity, List<Float>> DEALT = new HashMap<>(); private static float wrong; private static final Set<String> SEEN = new HashSet<>(); private static double far, high; private static Vec3 foeAt, meAt; private static float most;
    private static float dealt(Entity e) { float s = 0; for (float f : DEALT.getOrDefault(e, List.of())) s += f; return s; }
    private static List<Float> blows(Entity e) { return DEALT.getOrDefault(e, List.of()); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void harmed(LivingDamageEvent.Post e) { if (me == null || !(e.getSource().getEntity() instanceof LivingEntity by)) return; for (Stand s : STANDS) if (s.m == by) { if (Sides.friend(s.m, e.getEntity()) || e.getEntity() == sheep || e.getEntity() == folk) wrong += e.getNewDamage(); else DEALT.computeIfAbsent(e.getEntity(), k -> new ArrayList<>()).add(e.getNewDamage()); } }

    private static <T extends Mob> T mob(EntityType<T> t, double x, double z, float health, float attack) { return at(t, O.add(x, 0, z), health, attack); }
    private static <T extends Mob> T at(EntityType<T> t, Vec3 p, float health, float attack) {
        T m = t.create(l); m.goalSelector.removeAllGoals(g -> true); m.targetSelector.removeAllGoals(g -> true); m.setPersistenceRequired(); base(m, Attributes.MAX_HEALTH, health); base(m, Attributes.ATTACK_DAMAGE, attack); base(m, Attributes.ARMOR, 0); base(m, Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0); m.setHealth(health); m.moveTo(p.x, p.y, p.z, 0, 0); if (m instanceof AgeableMob a) a.setAge(0); l.addFreshEntity(m); MOBS.add(m); return m;
    }
    private static void base(LivingEntity m, Holder<Attribute> a, double v) { if (m.getAttribute(a) != null) m.getAttribute(a).setBaseValue(v); }
    private static Wolf wolf(double x, double z) { Wolf w = mob(EntityType.WOLF, x, z, 100, 10); tame(w); return w; }
    private static void tame(Wolf w) { w.setTame(true, false); w.setOwnerUUID(alice.getUUID()); base(w, Attributes.MAX_HEALTH, 100); base(w, Attributes.ATTACK_DAMAGE, 10); base(w, Attributes.ARMOR, 0); w.setHealth(100); w.setOrderedToSit(false); }
    private static Mob husk(double x, double z) { return mob(EntityType.HUSK, x, z, 150, 8); }
    private static void clean() { for (Stand s : STANDS) Skills.gone(s); STANDS.clear(); for (Mob m : MOBS) m.discard(); MOBS.clear(); DEALT.clear(); SEEN.clear(); wrong = 0; tick = 0; far = high = most = 0; two = null; foe2 = null; l.setDayTime(6000); l.setWeatherParameters(12000, 0, false, false); alice.removeAllEffects(); alice.getInventory().clearContent(); alice.teleportTo(l, O.x, Y + 1, O.z - 20, 0, 0); }
    /** An Echo at the middle that looks along z, a foe before it, a friend beside it, and two who have nothing to do with it. */
    private static void scene(String kit, int skill, double d) { clean(); me = stand(kit, skill, 0, 0); foe = husk(0, d); me.target = foe; ally = wolf(-1.5, -1.5); sheep = mob(EntityType.SHEEP, 1.6, Math.max(1.5, d), 30, 0); folk = mob(EntityType.VILLAGER, -1.6, Math.max(1.5, d), 30, 0); foeAt = foe.position(); meAt = me.m.position(); most = foe.getMaxHealth(); }
    private static Stand stand(String kit, int skill, double x, double z) { Stand s = new Stand(wolf(x, z), kit, skill); STANDS.add(s); Skills.reach(s); return s; }
    private static void watch() {
        Harm h = Harm.at(foe); if (h != null) { if (h.stunned()) SEEN.add("stun"); if (h.held()) SEEN.add("hold"); if (h.handicap("slow") > 0) SEEN.add("slow"); if (h.handicap("weaken") > 0) SEEN.add("weaken"); if (h.stat("short") > 0) SEEN.add("short"); if (h.blind > l.getGameTime()) SEEN.add("blind"); }
        if (foe.isOnFire()) SEEN.add("burn"); if (foe.hasEffect(MobEffects.GLOWING)) SEEN.add("reveal"); if (foe.getTarget() == me.m) SEEN.add("taunt"); high = Math.max(high, foe.getY() - Y); far = Math.max(far, me.m.position().distanceTo(meAt)); if (me.m.getY() > Y + 3) SEEN.add("high"); if (me.m.getAbsorptionAmount() > 0) SEEN.add("absorb");
        double d = foe.position().distanceTo(foeAt); if (d > 0.8) SEEN.add(foe.distanceTo(me.m) < foeAt.distanceTo(meAt) - 0.8 && foe.getZ() < foeAt.z - 0.5 ? "pull" : "push"); Harm a = Harm.at(ally); if (a != null) for (String k : List.of("attack", "steady", "speed", "haste", "ward", "missile_speed")) if (a.stat(k) > 0) SEEN.add(k + Math.round(a.stat(k)));
    }

    private static void add(String n, int ticks, Runnable setup, Runnable each, Runnable check) { CASES.add(new Case(n, ticks, setup, each == null ? () -> {} : each, check)); }
    /** An active skill: the distance of the foe, the damage in percent of the attack value (-1: any), and what else must be seen. */
    private static void act(String kit, double d, double percent, String... seen) { act(kit, d, percent, null, null, seen); }
    private static void act(String kit, double d, double percent, Runnable before, Runnable each, String... seen) {
        Kit.Skill s = Kit.of(kit).skills.get(0); double last = 1; for (Step x : s.steps()) last = Math.max(last, x.num("at") + x.num("delay") + x.num("seconds") + x.num("over") + x.num("every") * Math.max(x.num("beats"), x.num("count")));
        add(kit + " " + s.id(), Math.min(260, (int) (last * 20) + 30), () -> { scene(kit, 0, d); if (before != null) before.run(); if (!Skills.use(me, foe)) SEEN.add("refused"); check(s.id() + " starts and waits", !SEEN.contains("refused") && Skills.cooldown(me, 0) < 0.05 && !me.did.isEmpty(), "ready " + f(Skills.cooldown(me, 0)) + ", moves " + me.did); }, () -> { if (each != null) each.run(); watch(); }, () -> {
            double want = percent / 100 * 10, got = dealt(foe); List<String> miss = new ArrayList<>(); for (String q : seen) if (!SEEN.contains(q)) miss.add(q); check(s.id() + " does what it says", (percent < 0 || Math.abs(got - want) <= 0.15 + want * 0.02) && miss.isEmpty(), "damage " + f(got) + " of " + f(want) + " in " + blows(foe).size() + " blows; seen " + new TreeSet<>(SEEN) + (miss.isEmpty() ? "" : ", MISSING " + miss) + "; moved " + f(far) + ", foe up " + f(high) + " at " + foe.position().subtract(O)); 
            check(s.id() + " spares friends and bystanders", wrong == 0 && sheep.getHealth() == 30 && folk.getHealth() == 30, "wrong " + f(wrong) + ", sheep " + f(sheep.getHealth()) + ", villager " + f(folk.getHealth())); });
    }
    private static float hp; private static void allyHurt() { ally.setHealth(50); hp = 50; }
    private static void healed(String kit, double d, double heal, Runnable before, String... seen) { act(kit, d, -1, () -> { allyHurt(); if (before != null) before.run(); }, () -> { if (ally.getHealth() > hp + heal * 0.97) SEEN.add("healed"); most = Math.max(most, ally.getHealth()); if (ally.getHealth() > hp + heal * 1.25 + 0.6) SEEN.add("healed too much"); }, seen); }

    private static void actives() {
        act("brin_tallow", 5, 150, "push"); act("maelis_quill", 6, 172); act("odo_fenwick", 20, 235); act("bram_ostrel", 6, 0, "taunt", "weaken"); act("corvane_sill", 3, 140); act("nim_saltwhistle", 10, 198);
        act("ilse_marrow", 4, 0, "attack20", "steady1"); healed("tobin_reyl", 4, 4.5, null, "healed", "burn"); act("ivo_galewright", 8, 120, () -> foe2 = husk(3, 9), () -> { if (dealt(foe2) > 11) SEEN.add("second"); }, "stun", "second");
        healed("mirelle_tock", 4, 4, () -> { ally.invulnerableTime = 0; ally.hurt(l.damageSources().generic(), 10); hp = ally.getHealth(); }, "healed"); act("renna_kite", 9, 130); act("harlan_deepwell", 4, 204); act("tilda_fray", 2.5, 160, "push"); act("tam_fray", 5, 140, "pull");
        act("tilda_fray", 2.5, 240, () -> two = stand("tam_fray", 0, 1, -1), () -> { if (two.did.contains("punch")) SEEN.add("twin"); }, "twin"); add("both sides together", 1, () -> {}, null, () -> {}); act("quennel_ash", 6, 110, "reveal"); act("dorrit_vane", 5, 110, "hold");
        act("basil_cutwater", 8, 140, () -> { allyHurt(); ally.moveTo(O.x + 1, Y, O.z + 7.5); }, () -> { if (ally.getHealth() >= 54) SEEN.add("healed"); }, "slow", "healed"); act("caspar_bellweather", 6, 0, () -> ally.moveTo(O.x + 0.8, Y, O.z + 3), null, "stun", "haste20"); act("oriel_pike", 6, 140, "pull");
        act("fennimore_reef", 2.5, 90, null, SkillTest::arrow, "stopped"); act("una_drift", 10, 220); act("jory_flint", 8, 231); act("mab_thistledown", 10, 182, "hold"); act("silvan_rook", 4, 182, null, () -> { if (tick == 10) { float h = me.m.getHealth(); me.m.invulnerableTime = 0; me.m.hurt(l.damageSources().mobAttack(foe), 8); if (me.m.getHealth() == h) SEEN.add("blocked"); } }, "blocked"); act("kit_larkspur", 10, 130, "push");
        healed("thea_brine", 5, 6.6, () -> ally.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 2000)), "healed"); act("garrick_bolt", 4, 156, "speed15", "haste15"); act("nella_coil", 5, 100, "hold"); act("cass_orrery", 8, 204); act("wilder_moss", 7, 140, "slow"); act("briony_hask", 6, 120, "stun");
        act("evander_locke", 8, -1, null, () -> { if (tick % 20 == 5 && tick < 110) Skills.strike(me, foe); }); add("crescendo counted", 1, () -> {}, null, () -> { float each = 0; int n = 0; for (float x : blows(foe)) if (Math.abs(x - 3.9) < 0.05) { n++; each += x; } check("crescendo sends a note for each shot", n >= 5 && n <= 6, n + " notes, " + f(each)); });
        act("posy_grimm", 3, 150); act("toller_grey", 3, 182, "stun"); act("juniper_wells", 6, 195); act("finch_arbor", 9, 194); act("calla_reed", 4, 130, null, () -> { if (high > 1.5) SEEN.add("lifted"); }, "lifted"); act("orson_keel", 3, 160, "hold"); act("ashby_crane", 12, 213, "attack10"); act("merritt_vale", 6, 168, "hold");
        act("selwyn_tarr", 6, 272, null, () -> { if (tick > 5) foe.setPos(foe.getX() + (tick / 20 % 2 == 0 ? 0.12 : -0.12), foe.getY(), foe.getZ()); }, "slow"); healed("elia_harrow", 5, 5.5, null, "healed", "slow"); act("rusk_calder", 6, 0, null, () -> { arrow(); if (tick > 5 && tick < 90) foe.setDeltaMovement(0, foe.getDeltaMovement().y, foe.getZ() - O.z > 2.6 ? -0.2 : Math.min(0, foe.getDeltaMovement().z)); if (tick == 90 && foe.getZ() - O.z > 1.5) SEEN.add("barred"); }, "stopped", "barred"); act("ione_fable", 5, 140, "stun");
        act("kellan_wray", 8, 120, null, () -> { if (far > 10) SEEN.add("far"); }, "far"); act("damaris_holt", 9.5, 100, null, () -> { if (tick > 5 && tick < 60) foe.setPos(foe.getX(), foe.getY(), Math.max(O.z + 5, foe.getZ() - 0.12)); }, "ward20", "steady1"); act("pim_nettle", 3, 168); act("sorrel_knox", 10, 220, "reveal", "blind"); act("hollis_grand", 3, 234, "high", "stun");
        act("wren_everly", 10, 194, () -> { allyHurt(); ally.moveTo(O.x + 0.5, Y, O.z + 5); }, () -> { if (ally.getHealth() > 52.9) SEEN.add("healed"); }, "healed"); act("maris_lanternby", 6, 140, "pull"); act("lucerne_hale", 12, 183); act("leander_glass", 5, 161, "absorb"); act("tamsin_gale", 5, 0, "speed20", "missile_speed30", "short");
        act("corin_pell", 8, 150, "high"); act("kestrel_dray", 25, 214); act("nerida_bloom", 5, 276, "slow"); act("tansy_rivet", 5, 170); act("everard_moth", 4, 130, "push"); act("octavia_sterne", 5, 130, () -> foe.moveTo(O.x + 5, Y, O.z + 4), null, "hold");
    }
    private static Arrow shot;
    /** A foe behind the wall shoots at the Echo. */
    private static void arrow() { if (tick == 30) { shot = new Arrow(l, foe, new ItemStack(Items.ARROW), null); shot.setPos(O.x, Y + 1.2, O.z + 8); shot.setDeltaMovement(0, 0.05, -1.2); l.addFreshEntity(shot); foe.setPos(foe.getX(), foe.getY(), foe.getZ()); hp = me.m.getHealth(); } if (tick == 50 && me.m.getHealth() == hp && shot.getZ() > O.z + 1) SEEN.add("stopped"); }

    // ---------------------------------------------------------------- the passive ones

    private static float strike(int n) { float before = dealt(foe); for (int i = 0; i < n; i++) { foe.setHealth(150); strikeOnce(); } return dealt(foe) - before; }
    private static void satisfy(String w, String twin) {
        switch (w) { case "night", "dark" -> l.setDayTime(18000); case "rain", "gloom" -> { l.setWeatherParameters(0, 12000, true, false); l.setRainLevel(1); } case "twin" -> two = stand(twin, 3 - 4, 2, -2); case "far10" -> { foe.moveTo(O.x, Y, O.z + 12); foeAt = foe.position(); } case "air" -> { me.m.setNoGravity(true); me.m.setPos(O.x, Y + 0.6, O.z); me.m.setOnGround(false); }
            case "wet", "under" -> { for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(BlockPos.containing(O).offset(x, y, z), Blocks.WATER.defaultBlockState(), 2 | 16); } default -> {} }
    }
    private static void dry() { for (BlockPos p : BlockPos.betweenClosed(-10, Y - 1, -10, 10, Y + 5, 10)) if (l.getBlockState(p).isAir() == (p.getY() == Y - 1) || !l.getFluidState(p).isEmpty()) l.setBlock(p, (p.getY() == Y - 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2 | 16); }
    private static double base0; private static float v1, v2; private static int n0;
    private static float taken(LivingEntity e, DamageSource s, float a) { e.setHealth(e.getMaxHealth()); e.invulnerableTime = 0; float h = e.getHealth(); e.hurt(s, a); return h - e.getHealth(); }
    private static DamageSource arrowOf(LivingEntity by) { return l.damageSources().mobProjectile(by, by); }

    private static void passives() {
        for (Kit k : Kit.all()) for (int i = 1; i < 3; i++) { int n = i; Kit.Skill s = k.skills.get(i); int part = 0; for (Step p : s.steps()) passive(k, n, s, p, s.id() + (s.steps().size() > 1 ? " part " + ++part : "")); }
    }
    private static void passive(Kit k, int n, Kit.Skill s, Step p, String id) {
        double d = k.basic.is("kind", "melee") ? 1.6 : 4; String w = p.word("when");
        switch (p.block) {
            case "edge" -> { boolean chance = p.has("chance"), first = w.equals("first"), known = w.equals("known"), speed = p.has("speed");
                add(id, 90, () -> { scene(k.id, n, d); if (p.has("ignore")) base(foe, Attributes.ARMOR, 20); satisfy(w, ""); }, () -> { if (w.equals("air")) me.m.setOnGround(false); if (known && tick == 1) { CompoundKinds.add(me, "minecraft:husk"); }
                    if (tick == 70) { DEALT.clear(); hp = plain(); strike(1); if (chance) for (int q = 0; q < 119; q++) { foe.setHealth(150); strikeOnce(); } } if (first && tick == 80) strike(1); if (tick == 74 && speed) v2 = Harm.of(me.m).stat("speed"); },
                    () -> { List<Float> b = blows(foe); float a = b.isEmpty() ? 0 : b.get(0); if (chance) { long hit = b.stream().filter(x -> x > hp * 1.5).count(); check(id, hit >= 6 && hit <= 36, hit + " of " + b.size() + " blows through the armour, plain " + f(hp)); return; }
                        double want = p.has("ignore") ? through(p.num("ignore")) : hp * (1 + p.num("percent") / 100); check(id, Math.abs(a - want) < 0.06 && (!first || speed || b.size() > 1 && Math.abs(b.get(1) - hp) < 0.06) && (!speed || v2 == p.num("speed")), "blow " + f(a) + " of " + f(want) + ", plain " + f(hp) + (b.size() > 1 ? ", second " + f(b.get(1)) : "") + (speed ? ", faster by " + f(v2) : "")); dry(); }); }
            case "trait" -> trait(k, n, p, id, w, d);
            case "gift" -> gift(k, n, p, id, w, d);
            case "nth" -> nth(k, n, p, id, d);
            case "touch" -> touch(k, n, p, id, d);
            case "guard" -> add(id, 120, () -> { scene(k.id, n, d); v1 = v2 = 0; }, () -> { if (tick < 5) return; foe.setHealth(150); String what = p.word("what"); me.m.setYRot(0); me.m.yBodyRot = 0; DamageSource q = what.equals("missile") ? arrowOf(foe) : what.equals("magic") ? l.damageSources().indirectMagic(foe, foe) : l.damageSources().mobAttack(foe); v1++; if (taken(me.m, q, 5) == 0) v2++; },
                    () -> { float want = p.has("pause") ? 1 : p.num("chance") / 100 * v1, got = v2; float back = dealt(foe); boolean reply = p.has("answer") ? Math.abs(back - 6) < 0.1 : !p.has("part") || Math.abs(back - v1 * 2) < 0.2; check(id, Math.abs(got - want) <= (p.has("pause") || p.num("chance") == 100 ? 0 : want * 0.55 + 2) && reply, f(got) + " of " + f(v1) + " attacks did nothing, expected about " + f(want) + "; dealt back " + f(back)); });
            case "ward" -> add(id, 40, () -> { scene(k.id, n, d); satisfy(w, ""); }, () -> { if (w.equals("moving")) me.m.setPos(me.m.getX(), me.m.getY(), O.z + (tick % 2) * 0.3); }, () -> { String of = p.word("of"); me.m.setYRot(0); me.m.yBodyRot = 0; DamageSource q = of.equals("fire") ? l.damageSources().inFire() : of.equals("blast") ? l.damageSources().explosion(foe, foe) : l.damageSources().mobAttack(foe); float got = taken(me.m, q, 10); float want = 10 * (1 - p.num("percent") / 100), more = 0; for (Step o : k.skills.get(n).steps()) if (o != p && o.block.equals("ward") && (o.word("when").isEmpty() || w.isEmpty() && me.m.isUnderWater()) && o.is("of", of)) more += o.num("percent") / 10; want -= more; check(id, Math.abs(got - want) < 0.05, "a blow of 10 takes " + f(got) + " of " + f(want)); dry(); });
            case "answer" -> answer(k, n, p, id, w, d);
            case "kill" -> add(id, 60, () -> { scene(k.id, n, d); if (p.is("of", "ally")) Skills.HANDS.clear(); }, () -> { if (tick == 5) { Hand h = Skills.hand(me.m); h.cool = 100; foe.setHealth(1); if (p.is("of", "ally")) foe.hurt(l.damageSources().mobAttack(ally), 50); else strikeOnce(); } if (tick == 30) { v1 = Skills.hand(me.m).cool; v2 = Harm.of(me.m).stat("haste"); hp = me.m.isInvisible() ? 1 : 0; } }, () -> check(id, p.has("cooldown") ? Math.abs(v1 - 55) <= 1 : p.has("haste") ? v2 == p.num("haste") : hp == 1, "waits " + f(v1) + ", faster by " + f(v2) + ", unseen " + f(hp)));
            case "build" -> build(k, n, p, id, d);
            case "mark" -> add(id, 60, () -> { scene(k.id, n, d); }, () -> { if (tick == 5) { if (p.is("of", "allies")) foe.hurt(l.damageSources().mobAttack(ally), 2); else strikeOnce(); } if (tick == 20) { SEEN.clear(); if (foe.hasEffect(MobEffects.GLOWING)) SEEN.add("glow"); v1 = taken(foe, l.damageSources().mobAttack(ally), 10); v2 = taken(foe, l.damageSources().mobAttack(ally), 10); } }, () -> check(id, p.has("reveal") ? SEEN.contains("glow") : Math.abs(v1 - 10 * (1 + p.num("percent") / 100)) < 0.05 && (p.num("times") == 0 || Math.abs(v2 - 10) < 0.05), "friend deals " + f(v1) + " then " + f(v2) + ", " + SEEN));
            case "care" -> care(k, n, p, id, w, d);
            case "rescue" -> add(id, 60, () -> { scene(k.id, n, d); v1 = 0; if (p.is("what", "fall")) ally.setHealth(3); else { ally.moveTo(O.x - 3, Y + 12, O.z); ally.setNoGravity(true); } }, () -> { if (p.is("what", "water")) { if (tick < 30) { ally.fallDistance = 9; ally.setOnGround(false); } } else if (tick == 10) { ally.invulnerableTime = 0; ally.hurt(l.damageSources().mobAttack(foe), 40); v1 = ally.getHealth(); ally.invulnerableTime = 0; ally.hurt(l.damageSources().mobAttack(foe), 40); } }, () -> check(id, p.is("what", "fall") ? Math.abs(v1 - 1) < 0.01 && !ally.isAlive() : ally.distanceTo(me.m) < 3, "health " + f(v1) + ", the second time " + (ally.isAlive() ? "too" : "not") + "; " + f(ally.distanceTo(me.m)) + " away"));
            case "legs" -> legs(k, n, p, id, d);
            case "orbit" -> orbit(k, n, p, id, d);
            case "copy" -> add(id, 130, () -> { scene(k.id, n, d); two = stand("garrick_bolt", 2, 3, -3); Skills.gone(two); STANDS.remove(two); two = stand("rusk_calder", 1, 3, -3); base(foe, Attributes.ARMOR, 20); }, () -> { if (tick == 120) { hp = plain(); strikeOnce(); } }, () -> check(id, !blows(foe).isEmpty() && Math.abs(blows(foe).get(0) - through(10)) < 0.05, "half of Rip Cut: " + blows(foe) + " of " + f(through(10)) + ", plain " + f(hp)));
            case "swap" -> add(id, 60, () -> { scene(k.id, n, d); ally.moveTo(O.x - 6, Y, O.z + 5); ally.setHealth(10); foe.moveTo(O.x - 5, Y, O.z + 7); foeAt = ally.position(); }, null, () -> check(id, me.m.position().distanceTo(foeAt) < 1 && ally.position().distanceTo(meAt) < 1, "Echo at " + me.m.position().subtract(O) + ", friend at " + ally.position().subtract(O)));
            default -> check(id, false, "no test for " + p.block); }
    }
    /** The foe is put back first: every blow throws it a little. */
    private static void strikeOnce() { foe.setPos(foeAt.x, Y, foeAt.z); foe.setDeltaMovement(Vec3.ZERO); Skills.strike(me, foe); }
    /** What a plain blow of this Echo does to this foe. */
    private static float plain() { return foe.getArmorValue() > 0 ? (float) through(0) : 10; }
    /** A blow of ten through twenty points of armour of which so many percent are ignored. */
    private static double through(double ignore) { double r = 10 - net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(foe, 10, l.damageSources().mobAttack(me.m), 20, 0); return 10 - r * (1 - ignore / 100); }
    /** Field Notes from an earlier day. */
    private static final class CompoundKinds { static void add(Stand s, String kind) { var t = new net.minecraft.nbt.CompoundTag(); var a = new net.minecraft.nbt.ListTag(); a.add(net.minecraft.nbt.StringTag.valueOf(kind)); t.put("kinds", a); Skills.load(s, t); } }

    private static void trait(Kit k, int n, Step p, String id, String w, double d) {
        Step s = p.part("stats"); String key = s.keys().iterator().next();
        if (s.has("comes_back")) { add(id, 80, () -> scene(k.id, n, 6), () -> { if (tick == 5) strikeOnce(); }, () -> check(id, blows(foe).size() == 2 && Math.abs(blows(foe).get(0) - 10) < 0.05 && Math.abs(blows(foe).get(1) - 6) < 0.05, "blows " + blows(foe))); return; }
        if (s.has("returns") || s.has("lamps")) { add(id, 80, () -> scene(k.id, n, 8), () -> { if (tick == 5) { strikeOnce(); foe.setPos(O.x + 4, Y, O.z + 8); } if (tick == 8) n0 = SkillNet.sent; }, () -> check(id, s.has("returns") ? blows(foe).size() == 1 : lamps > 0, "blows " + blows(foe) + ", lamps " + lamps)); return; }
        if (s.has("sweep") || s.has("second")) { add(id, 30, () -> { scene(k.id, n, 1.6); foe2 = husk(s.has("sweep") ? 1.8 : 0, s.has("sweep") ? 1.8 : 3); base0 = Skills.reach(me); }, () -> { if (tick == 5) strikeOnce(); }, () -> check(id, blows(foe).size() == 1 && blows(foe2).size() == 1 && dealt(foe2) > 9.9, "first " + blows(foe) + ", second " + blows(foe2) + ", reach " + f(Skills.reach(me)))); return; }
        add(id, 40, () -> { scene(k.id, n, d); satisfy(w, p.word("twin")); }, () -> { if (tick == 25 && s.has("stunned")) { Harm.of(me.m).hold(null, 40, true); v1 = Harm.of(me.m).stunned - l.getGameTime(); } if (tick == 25 && s.has("deaf")) { Hand h = new Hand(new Stand(husk(6, 6), "toller_grey", 0), Kit.of("toller_grey")); h.target = me.m; h.effects(me.m, k0("toller_grey"), O); v1 = Harm.of(me.m).stunned() ? 1 : 0; } }, () -> {
            Harm h = Harm.of(me.m); switch (key) { case "reach" -> { double want = k.basic.num("range") > 0 ? k.basic.num("range") : 1.9 + s.num("reach"); check(id, Math.abs(Skills.reach(me) - want) < 0.01, "reach " + f(Skills.reach(me))); }
                case "stunned" -> check(id, v1 == 20, "a stun of 40 ticks lasts " + f(v1)); case "deaf" -> check(id, v1 == 0, "stunned by the bell " + f(v1)); case "steady_aim" -> check(id, Skills.hand(me.m).trait("steady_aim") == 1, "leads its shots on the move as when standing");
                case "steady", "sure" -> { boolean no = !h.move(new Vec3(2, 0, 0), 4); h.handicap("slow", "x", 50, 40, 1); check(id, no && (!s.has("sure") || h.handicap("slow") == 0), "pushed " + !no + ", slowed " + f(h.handicap("slow"))); }
                case "ward" -> { float got = taken(me.m, l.damageSources().mobAttack(foe), 10); check(id, Math.abs(got - 9) < 0.05, "a blow of 10 takes " + f(got)); } case "haste" -> check(id, Skills.pace(me, 24) == Math.round(24 / (1 + s.num("haste") / 100)), "24 ticks become " + Skills.pace(me, 24)); case "swim" -> check(id, me.m.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED) == 2, "swims " + f(me.m.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED)) + " times as fast"); default -> check(id, false, "no test for " + key); } });
    }
    private static Step k0(String kit) { for (Step s : Kit.of(kit).skills.get(0).steps()) if (!s.part("hit").empty()) return s.part("hit"); return Step.NONE; }
    private static int lamps;

    private static void gift(Kit k, int n, Step p, String id, String w, double d) {
        Step s = p.part("stats"); String key = s.keys().iterator().next(); boolean onFoe = p.is("on", "foe");
        add(id, 60, () -> { scene(k.id, n, d); satisfy(w, ""); alice.teleportTo(l, O.x + 1.2, Y, O.z - 1.5, 0, 0); alice.setNoGravity(true); if (key.equals("cooldown")) two = stand("brin_tallow", 0, 2, -2); if (key.equals("ground")) { foe.setPos(O.x, Y + 5, O.z + 2); } }, () -> {
            if (tick == 12 && key.equals("cooldown")) { Skills.hand(two.m).cool = 200; v1 = 200; } if (key.equals("hunger") && tick == 20) { alice.getFoodData().setExhaustion(0); } if (key.equals("hunger") && tick == 33) alice.getFoodData().addExhaustion(2); if (key.equals("timber")) { if (tick == 20) alice.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_AXE)); if (tick == 36) alice.getMainHandItem().setDamageValue(8); }
            if (key.equals("potion") && tick == 20) alice.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400)); if (key.equals("ground") && tick == 14) { foe.setPos(O.x, Y + 5, O.z + 2); foe.setDeltaMovement(0, 0.4, 0); } if (key.equals("ground") && tick == 15) v1 = (float) foe.getY(); if (key.equals("ground") && tick == 19) v2 = (float) foe.getY(); if (key.equals("tired") && tick == 40) { v1 = 0; for (int i = 0; i < 40; i++) if (taken(ally, l.damageSources().mobAttack(foe), 3) == 0) v1++; }
            if (key.equals("warm") && tick == 30) ally.setTicksFrozen(100); }, () -> {
            Harm a = Harm.of(onFoe ? foe : ally); float v = s.num(key), got = onFoe && !key.equals("ground") ? a.handicap(key) : a.stat(key); String extra = ""; boolean ok = got == v;
            switch (key) { case "missile_ward", "blast_ward", "cold_ward" -> { float t = taken(ally, key.equals("missile_ward") ? arrowOf(foe) : key.equals("blast_ward") ? l.damageSources().explosion(foe, foe) : l.damageSources().freeze(), 10); ok &= Math.abs(t - 10 * (1 - v / 100)) < 0.05; extra = "a blow of 10 takes " + f(t); }
                case "weaken" -> { float t = taken(ally, l.damageSources().mobAttack(foe), 10); ok &= Math.abs(t - 10 * (1 - v / 100)) < 0.05; extra = "its blow of 10 takes " + f(t); } case "expose" -> { float t = taken(foe, l.damageSources().mobAttack(ally), 10); ok &= Math.abs(t - 10 * (1 + v / 100)) < 0.05; extra = "a blow of 10 takes " + f(t); }
                case "damage" -> { float t = taken(foe, l.damageSources().mobAttack(ally), 10); ok &= Math.abs(t - 11.5) < 0.05; extra = "a blow of 10 deals " + f(t); } case "speed" -> { double q = ally.getAttributeValue(Attributes.MOVEMENT_SPEED) / ally.getAttributeBaseValue(Attributes.MOVEMENT_SPEED); ok &= Math.abs(q - 1 - v / 100) < 0.001; extra = "walks " + f(q); } case "slow" -> { double q = foe.getAttributeValue(Attributes.MOVEMENT_SPEED) / foe.getAttributeBaseValue(Attributes.MOVEMENT_SPEED); ok &= Math.abs(q - 1 + v / 100) < 0.001; extra = "walks " + f(q); }
                case "haste" -> { Stand t = new Stand(ally, "brin_tallow", 0); int q = Skills.pace(t, 100); Skills.gone(t); ok &= q == Math.round(100 / (1 + v / 100)); extra = "100 ticks become " + q; } case "cooldown" -> { float c = Skills.hand(two.m).cool, want = 200 - 47 * 1.06f; ok &= Math.abs(c - want) < 1.6; extra = "of 200 ticks " + f(c) + " are left, expected " + f(want); }
                case "hunger" -> { float t = alice.getFoodData().getExhaustionLevel(); ok = Harm.of(alice).stat(key) == v && Math.abs(t - 1) < 0.1; extra = "tired by " + f(t) + " of 2"; } case "timber" -> { int t = alice.getMainHandItem().getDamageValue(); ok = t == 4; extra = "wear " + t + " of 8"; } case "potion" -> { var q = alice.getEffect(MobEffects.MOVEMENT_SPEED); ok = q != null && q.getDuration() > 440 && q.getDuration() <= 500; extra = "potion of 400 has " + (q == null ? "gone" : q.getDuration()) + " left after 40"; }
                case "xp" -> { ExperienceOrb o = new ExperienceOrb(l, 0, 0, 0, 100); net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerXpEvent.PickupXp(alice, o)); ok = o.value == 115; extra = "an orb of 100 gives " + o.value; } case "warm" -> { ok &= ally.getTicksFrozen() == 0; extra = "frozen " + ally.getTicksFrozen(); } case "wade" -> { ok &= ally.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 1; } case "steady" -> { ok = true; extra = "only aboard, tried there"; } case "ground" -> { ok = v1 - v2 > 1.2; extra = "falls " + f(v1 - v2) + " in four ticks"; } case "tired" -> { ok &= v1 == 4; extra = f(v1) + " of 40 blows fail"; } default -> ok = false; }
            check(id, ok, key + " " + f(got) + " of " + f(v) + ", " + extra + (wrong > 0 ? ", hurt friends" : "")); dry(); });
    }

    private static void nth(Kit k, int n, Step p, String id, double d) {
        int every = Math.max(1, Math.round(p.num("every", 1))); boolean chance = p.has("chance"); int hits = chance ? 100 : p.has("jump") || p.has("mine") ? every : every * 2;
        add(id, chance ? 260 : hits * 12 + 60, () -> { scene(k.id, n, p.has("shot") ? 1.6 : d); if (p.has("jump")) foe2 = husk(3, 4); v1 = v2 = 0; }, () -> { foe.setHealth(150); if (chance ? tick > 5 && tick % 2 == 0 && tick <= 205 : tick >= 12 && tick % 12 == 0 && tick / 12 <= hits) { foe.setPos(O.x, Y, O.z + (p.has("shot") ? 1.6 : d)); foe.setDeltaMovement(Vec3.ZERO); Skills.strike(me, foe); }
            // the hand is too short for this one
            if (p.has("shot") && tick == hits * 12 - 6) SEEN.add("near " + f(me.m.distanceTo(foe))); if (p.has("hit") || p.has("gust")) { double m = foe.position().distanceTo(O.add(0, 0, d)); if (tick / 12 == every || p.has("shot") || p.has("gust")) v1 = Math.max(v1, (float) m); if (Harm.of(foe).stunned()) SEEN.add("stun"); } if (p.has("mine") && tick == hits * 12 + 30) { DEALT.clear(); foe.setPos(O.x, Y, O.z + d); } }, () -> {
            List<Float> b = blows(foe); String all = b.toString(); boolean ok; if (chance) ok = b.size() > hits + 4 && b.size() < hits + 32; else if (p.has("twice")) ok = b.size() == hits + 2 && Math.abs(b.get(every - 1) - 10 * p.num("twice") / 100) < 0.05; else if (p.has("power")) ok = b.size() == hits && Math.abs(b.get(every - 1) - p.num("power") / 10) < 0.05 && Math.abs(b.get(0) - 10) < 0.05; else if (p.has("more")) ok = b.size() == hits && Math.abs(b.get(every - 1) - 10 - p.num("more") / 10) < 0.05;
            else if (p.has("jump")) ok = b.size() == hits && blows(foe2).size() == 1; else if (p.has("mine")) ok = b.size() == 1 && Math.abs(b.get(0) - 6) < 0.05; else ok = b.size() == hits; if (p.part("hit").has("push")) ok &= v1 > p.part("hit").num("push") * 0.6; if (p.part("hit").has("pull")) ok &= v1 > 0.2 || d < 2; if (p.part("hit").has("stun")) ok &= SEEN.contains("stun"); if (p.has("gust")) ok &= gusts(p); check(id, ok && wrong == 0, "blows " + (chance ? b.size() + " for 100" : all) + ", foe moved " + f(v1) + " " + SEEN + (foe2 != null ? ", second " + blows(foe2) : "")); });
    }
    private static boolean gusts(Step p) { Mob small = husk(1.5, 0.5); base(small, Attributes.MAX_HEALTH, 20); small.setHealth(20); Moves.gust(Skills.hand(me.m), p.num("gust")); Harm h = Harm.at(small), b = Harm.at(foe); return h != null && h.tick(l.getGameTime()) && small.getDeltaMovement().horizontalDistance() > 0.3; }
    private static void touch(Kit k, int n, Step p, String id, double d) {
        Step h = p.part("hit"); int times = p.has("chance") ? 60 : p.turn().isEmpty() ? Math.max(1, Math.round(p.num("stacks", 1))) : 3;
        add(id, times * 4 + 130, () -> { scene(k.id, n, d); v1 = v2 = 0; me.m.setHealth(50); }, () -> { if (tick < 100) foe.setHealth(150); if (tick >= 5 && (tick - 5) % 4 == 0 && (tick - 5) / 4 < times) strikeOnce(); Harm x = Harm.of(foe); v1 = Math.max(v1, x.handicap(h.has("slow") ? "slow" : "expose")); if (foe.isOnFire()) SEEN.add("burn"); if (x.handicap("slow") > 0) SEEN.add("slow"); if (me.m.getHealth() > 50.5) SEEN.add("self"); }, () -> {
            boolean ok; List<Float> b = blows(foe); if (p.has("echo")) ok = b.size() == 2 && Math.abs(b.get(1) - 10 * p.num("echo") / 100) < 0.05; else if (!p.turn().isEmpty()) ok = SEEN.containsAll(List.of("burn", "slow", "self")); else if (h.has("bleed")) { long dots = b.stream().filter(x -> Math.abs(x - 2) < 0.05).count(); ok = dots >= 4 && dots <= 20; } else if (h.has("burn")) ok = SEEN.contains("burn"); else { String q = h.has("slow") ? "slow" : "expose"; ok = Math.abs(v1 - Math.min(q.equals("slow") ? 80 : 50, h.num(q) * p.num("stacks", 1))) < 0.05 && Harm.of(foe).handicap(q) == 0; } check(id, ok, "blows " + (b.size() > 12 ? b.size() : b) + ", most " + f(v1) + ", " + SEEN); });
    }
    private static void answer(Kit k, int n, Step p, String id, String w, double d) {
        add(id, 100, () -> { scene(k.id, n, w.equals("near3") ? 2.5 : w.equals("bump") ? 1 : 1.6); foe.setPos(O.x + (w.equals("bump") ? 0.2 : 0), Y, foe.getZ()); foeAt = foe.position(); }, () -> { if (w.equals("bump") && tick < 40) me.m.setPos(O.x, Y, O.z + (tick % 2) * 0.1); if (tick == 6 && !w.equals("near3") && !w.equals("bump")) taken(p.is("of", "allies") ? ally : me.m, l.damageSources().mobAttack(foe), 8); if (me.m.isInvisible()) SEEN.add("hidden"); if (Harm.of(foe).handicap("slow") > 0) SEEN.add("slow"); }, () -> {
            Step h = p.part("hit"); double got = dealt(foe), want = p.has("back") ? 2 : h.has("dmg") ? 10 * h.num("dmg") / 100 : h.has("sting") ? 10 * h.num("sting") / 100 * h.second("sting", 3) : 0; boolean ok = Math.abs(got - want) < 0.06; if (p.has("hop")) ok &= me.m.position().distanceTo(meAt) > p.num("hop") - 1; if (p.has("hide")) ok &= SEEN.contains("hidden"); if (h.has("slow")) ok &= SEEN.contains("slow"); if (h.has("shove")) ok &= Math.abs(foe.getX() - foeAt.x) > 1; check(id, ok, "dealt back " + f(got) + " of " + f(want) + ", Echo went " + f(me.m.position().distanceTo(meAt)) + ", foe " + f(foe.position().distanceTo(foeAt)) + " " + SEEN); });
    }
    private static void build(Kit k, int n, Step p, String id, double d) {
        String by = p.word("by"); int ticks = by.equals("fight") ? 1120 : by.equals("run") ? 330 : by.equals("patience") ? 260 : 280;
        add(id, ticks, () -> { scene(k.id, n, d); v1 = v2 = 0; }, () -> { foe.setHealth(150); String stat = p.word("stat"); Harm h = Harm.of(me.m); if (by.equals("run")) { if (tick < 260) me.m.setPos(O.x, Y, O.z - (tick % 60) * 0.1); } else if (by.equals("hit") || by.equals("hits")) { if (tick % 8 == 0 && tick <= 120) strikeOnce(); } else if (by.equals("patience")) { if (tick == 5 || tick == 65) strikeOnce(); } if (!stat.equals("next") && !stat.equals("stamp")) v1 = Math.max(v1, h.stat(stat)); if (by.equals("fight") && tick == 1100) me.target = null; v2 = h.stat(stat); }, () -> {
            List<Float> b = blows(foe); boolean ok = switch (by) { case "patience" -> b.size() == 2 && Math.abs(b.get(1) - 11.8) < 0.65; case "hits" -> b.size() >= 10 && Math.abs(b.get(4) - 16) < 0.05 && Math.abs(b.get(9) - 16) < 0.05 && Math.abs(b.get(5) - 10) < 0.05; case "fight" -> v1 == 5; default -> v1 == p.num("most") && v2 == 0; }; check(id, ok, "most " + f(v1) + ", at the end " + f(v2) + ", blows " + b); });
    }
    private static void care(Kit k, int n, Step p, String id, String w, double d) {
        add(id, 210, () -> { scene(k.id, n, d); satisfy(w, ""); ally.moveTo(O.x - 1.5, Y, O.z + 1); ally.setHealth(50); me.m.setHealth(50); alice.teleportTo(l, O.x + 1.2, Y, O.z - 1.5, 0, 0); alice.setNoGravity(true); ItemStack i = new ItemStack(Items.IRON_CHESTPLATE); i.setDamageValue(50); alice.setItemSlot(EquipmentSlot.CHEST, i); v1 = 0; }, () -> { if (tick < 100) ally.setAirSupply(50); else v1 = Math.max(v1, ally.getAirSupply()); if (tick == 5) { hp = ally.getHealth(); v2 = me.m.getHealth(); } }, () -> {
            double secs = 205.0 / 20; int beats = (int) (secs / p.num("every", 1)); boolean self = p.has("radius") && p.num("radius") == 0; switch (p.word("what")) { case "air" -> check(id, v1 >= 299, "air " + f(v1)); case "sight" -> check(id, alice.hasEffect(MobEffects.NIGHT_VISION) || self, "owner sees in the dark " + alice.hasEffect(MobEffects.NIGHT_VISION)); case "armor" -> { int t = 50 - alice.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(); check(id, Math.abs(t - beats) <= 1 && t > 0, t + " points in ten seconds, expected " + beats); } default -> { float got = self ? me.m.getHealth() - v2 : ally.getHealth() - hp; check(id, Math.abs(got - beats * p.num("amount")) <= p.num("amount") + 0.01 && got > 0, "healed " + f(got) + ", expected " + f(beats * p.num("amount"))); } } dry(); });
    }
    private static void legs(Kit k, int n, Step p, String id, double d) {
        String w = p.word("what"); add(id, 70, () -> { scene(k.id, n, d); v1 = 0; if (w.equals("water")) for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 3; y++) l.setBlock(BlockPos.containing(O).offset(x, y, z), (Math.max(Math.abs(x), Math.abs(z)) == 3 ? Blocks.STONE : Blocks.WATER).defaultBlockState(), 2 | 16); if (w.equals("water")) me.m.setPos(O.x, Y + 2.6, O.z); if (w.equals("nofall") || w.equals("glide")) me.m.setPos(O.x, Y + 8, O.z); }, () -> { v1 = Math.max(v1, (float) -me.m.getDeltaMovement().y); }, () -> {
            if (w.equals("nofall") || w.equals("glide")) { double j = me.m.getAttributeValue(Attributes.JUMP_STRENGTH) / me.m.getAttributeBaseValue(Attributes.JUMP_STRENGTH); check(id, me.m.getHealth() == 100 && (w.equals("nofall") || v1 < 0.3 && Math.abs(j * j - 1 - p.num("jump") / 100) < 0.02), "health " + f(me.m.getHealth()) + ", fell at most " + f(v1) + " a tick, jumps " + f(j * j) + " times as high"); } else if (w.equals("climb")) check(id, me.m.getAttributeValue(Attributes.STEP_HEIGHT) >= 2, "steps " + f(me.m.getAttributeValue(Attributes.STEP_HEIGHT))); else check(id, me.m.getY() > Y + 1.9 && (me.m.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY) == 1) != p.has("slow"), "stands " + f(me.m.getY() - Y) + " high in water three deep"); dry(); });
    }
    private static void orbit(Kit k, int n, Step p, String id, double d) {
        String w = p.word("what"); add(id, w.equals("hurt") ? 105 : 40, () -> { scene(k.id, n, w.equals("hurt") ? 2 : d); v1 = 0; }, () -> { foe.setHealth(150); if (!w.equals("hurt") && tick >= 10 && tick < 16) if (taken(w.equals("hit") ? ally : me.m, w.equals("hit") ? l.damageSources().mobAttack(foe) : arrowOf(foe), 5) == 0) v1++; }, () -> check(id, w.equals("hurt") ? Math.abs(dealt(foe) - 2.5 * 5) <= 2.6 : v1 == p.num("count"), w.equals("hurt") ? "five seconds take " + f(dealt(foe)) : f(v1) + " of 6 attacks caught"));
    }

    // ---------------------------------------------------------------- rules, a deck, and many at once

    private static void rules() {
        add("holds do not follow each other", 5, () -> { scene("nella_coil", 1, 4); Harm h = Harm.of(foe); boolean one = h.hold(null, 20, true), again = h.hold(Skills.hand(me.m), 20, true); check("one hold at a time", one && !again, one + " " + again); }, null, () -> {});
        add("bosses are not held", 5, () -> { scene("nella_coil", 0, 4); base(foe, Attributes.MAX_HEALTH, 300); Harm h = Harm.of(foe); h.handicap("slow", "x", 50, 40, 1); check("bosses are not held, thrown or lifted, and slowed by half", !h.hold(null, 20, true) && !h.move(new Vec3(3, 0, 0), 4) && h.handicap("slow") == 25, "slow " + h.handicap("slow")); }, null, () -> {});
        add("gifts have a limit", 5, () -> { scene("nella_coil", 0, 4); Harm h = Harm.of(ally); for (String q : List.of("basil_cutwater", "lucerne_hale", "garrick_bolt", "caspar_bellweather")) for (Kit.Skill s : Kit.of(q).skills) for (Step p : s.steps()) { Step a = p.part("stats").has("haste") ? p.part("stats") : p.part("ally").part("stats"); if (a.has("haste")) { h.gift(q, a, 1, 50); h.gift(q, a, 1, 50); } } check("attack speed from four friends stops at 40 percent", h.stat("haste") == 40, f(h.stat("haste"))); }, null, () -> {});
        add("animals of others", 60, () -> { scene("toller_grey", 0, 2); Wolf w = mob(EntityType.WOLF, 0.8, 1.5, 40, 4); w.setTame(true, false); w.setOwnerUUID(UUID.randomUUID()); w.setHealth(40); foe2 = w; Skills.use(me, foe); }, null, () -> check("somebody else's animal is left alone", foe2.getHealth() == 40 && dealt(foe) > 10, "health " + f(foe2.getHealth())));
        add("switched off", 60, () -> { scene("brin_tallow", 1, 3); }, null, () -> check("a skill that is switched off does not start", !Skills.use(me, foe) && dealt(foe) == 0, "dealt " + f(dealt(foe))));
        add("by itself", 80, () -> scene("brin_tallow", 0, 3), null, () -> check("the active skill starts by itself", dealt(foe) > 14 && Skills.cooldown(me, 0) < 0.5, "dealt " + f(dealt(foe)) + ", ready " + f(Skills.cooldown(me, 0))));
        add("a ghastly lot", 1, () -> {}, null, () -> check("no skill leaves blocks or holes", floor() == 0, floor() + " blocks changed"));
    }
    private static int floor() { int n = 0; for (BlockPos p : BlockPos.betweenClosed(-30, Y - 1, -30, 30, Y + 6, 40)) if (l.getBlockState(p).isAir() == (p.getY() == Y - 1)) n++; return n; }
    private static Vessel ship; private static Vec3 sea, begun; private static double turned; private static final Map<String, float[]> ABOARD = new LinkedHashMap<>();
    private static Vessel hull(Vec3 at) {
        BlockPos c = BlockPos.containing(at.x, 220, at.z); List<BlockPos> all = new ArrayList<>(); for (int z = -14; z <= 14; z++) for (int x = -5; x <= 5; x++) for (int y = 0; y <= 1; y++) if (y == 0 || Math.abs(z) == 14 || Math.abs(x) == 5) all.add(c.offset(x, y, z));
        for (BlockPos p : all) l.setBlock(p, p.equals(c) ? com.raftime.endlessocean.Reg.RAFT_CORE.get().defaultBlockState().setValue(com.raftime.endlessocean.block.RaftCoreBlock.FACING, Direction.SOUTH) : Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16); Vessel v = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); v.owner = alice.getUUID(); v.ownerName = "Alice"; Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z)); return v;
    }
    private static Vec3 deck(double x, double z) { return Ships.toWorld(ship.sub(l).logicalPose(), new Vec3(ship.core.getX() + 0.5 + x, ship.core.getY() + 1.05, ship.core.getZ() + 0.5 + z)); }
    private static Mob aboard(EntityType<? extends Mob> t, double x, double z) { Vec3 p = deck(x, z); Mob m = at(t, p, t == EntityType.HUSK ? 150 : 100, 10); if (m instanceof Wolf w) tame(w); return m; }
    /** The owner on her bow, so that she is not left alone. */
    private static void board() { ShipSpots.put(alice, ship.sub(l), new Vec3(ship.core.getX() + 0.5, ship.core.getY() + 1.05, ship.core.getZ() + 12.5)); l.getChunkSource().move(alice); }
    private static int planks; private static int planks() { int n = 0; for (int z = -14; z <= 14; z++) for (int x = -5; x <= 5; x++) for (int y = 0; y <= 3; y++) if (!l.getBlockState(ship.core.offset(x, y, z)).isAir()) n++; return n; }
    /** Damage on the deck of a ship that turns and sails while it happens. */
    private static void sail(String kit, double d, double percent, String... seen) {
        Kit.Skill s = Kit.of(kit).skills.get(0); add(kit + " aboard", 170, () -> { clean(); board(); me = new Stand(aboard(EntityType.WOLF, 0, -5), kit, -1); STANDS.add(me); foe = aboard(EntityType.HUSK, 0, -5 + d); me.target = foe; ally = aboard(EntityType.WOLF, -2, -6); sheep = aboard(EntityType.SHEEP, 3, -9); folk = aboard(EntityType.VILLAGER, -3, -9); sheep.setHealth(30); folk.setHealth(30); foeAt = foe.position(); meAt = me.m.position(); }, () -> {
            board(); double yaw = ship.yaw; if (tick >= 25) ShipPhysics.push(ship, (Math.sin(yaw) * 5 - ship.motion.vx) * 0.3, 0, (Math.cos(yaw) * 5 - ship.motion.vz) * 0.3, 0, (0.15 - ship.motion.wy) * 0.3, 0); if (tick == 40) { begun = ship.at; turned = yaw; me.only = 0; check(s.id() + " starts aboard", Fleet.under(me.m) == ship && Skills.use(me, foe), "stands on " + (Fleet.under(me.m) == ship)); } if (tick > 40) watch(); }, () -> { double want = percent / 10; double way = ship.at.subtract(begun).horizontalDistance(), bend = Math.abs(Math.toDegrees(Math.IEEEremainder(ship.yaw - turned, Math.PI * 2))); boolean on = Fleet.under(me.m) == ship; List<String> miss = new ArrayList<>(); for (String q : seen) if (!SEEN.contains(q)) miss.add(q); check(s.id() + " works on a ship under way", Math.abs(dealt(foe) - want) <= 0.15 + want * 0.02 && on && way > 12 && bend > 10 && miss.isEmpty() && wrong == 0, "damage " + f(dealt(foe)) + " of " + f(want) + ", still aboard " + on + ", ship made " + f(way) + " blocks and turned " + f(bend) + " degrees" + (miss.isEmpty() ? "" : ", MISSING " + miss)); });
    }
    private static void voyage() {
        add("launch", 320, () -> { clean(); sea = com.raftime.endlessocean.test.ClientDemo.openSea(l); alice.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(alice); }, () -> { if (tick == 200) ship = hull(sea); }, () -> { planks = planks(); check("the test ship floats", ship.sub(l) != null, "at " + ship.at + ", " + planks + " blocks"); });
        sail("brin_tallow", 5, 150); sail("kellan_wray", 6, 120); sail("renna_kite", 8, 130); sail("corin_pell", 7, 150); sail("pim_nettle", 3, 168); sail("hollis_grand", 3, 234); sail("una_drift", 9, 220); sail("dorrit_vane", 4, 110, "hold"); sail("tansy_rivet", 4, 170); sail("everard_moth", 4, 130);
        add("mending", 60, () -> { clean(); board(); me = new Stand(aboard(EntityType.WOLF, 0, -5), "rusk_calder", -1); STANDS.add(me); for (int i = 0; i < 8; i++) ShipDurability.damage(l, ship.core.offset(i - 3, 0, 8), 45, ShipDurability.Cause.PLAYER); v1 = Skills.torn(l, ship); }, () -> { if (tick == 20) { me.only = 0; Skills.use(me, null); v2 = Skills.torn(l, ship); hp = 0; for (int i = 0; i < 6; i++) hp += Skills.mend(l, ship, 50); } }, () -> check("Lay the Keel mends the hull, and all together at most 200 points", Math.abs(v1 - v2 - 45) < 0.5 && Math.abs(hp - 155) < 0.5, "torn " + f(v1) + ", then " + f(v2) + ", six more menders gave " + f(hp)));
        add("steady aboard", 60, () -> { clean(); board(); me = new Stand(aboard(EntityType.WOLF, 0, -5), "nella_coil", 2); STANDS.add(me); ally = aboard(EntityType.WOLF, 2, -5); }, null, () -> check("Well Belayed holds friends aboard", !Harm.of(ally).move(new Vec3(3, 0, 0), 4), "steady " + f(Harm.of(ally).stat("steady"))));
        add("hull whole", 1, () -> {}, null, () -> check("skills break nothing on the ship", planks() == planks, planks() + " of " + planks + " blocks"));
        String[] twelve = {"brin_tallow", "lucerne_hale", "damaris_holt", "nerida_bloom", "finch_arbor", "elia_harrow", "cass_orrery", "garrick_bolt", "tamsin_gale", "harlan_deepwell", "selwyn_tarr", "maris_lanternby"};
        add("twelve at once", 600, () -> { clean(); alice.teleportTo(l, O.x, Y + 1, O.z - 12, 0, 0); me = null; for (int i = 0; i < 12; i++) { Stand s = stand(twelve[i], 3, i % 4 * 2 - 3, i / 4 * -2); if (me == null) me = s; } for (int i = 0; i < 12; i++) { Mob m = husk(i % 6 * 2 - 5, 5 + i / 6 * 2); base(m, Attributes.MAX_HEALTH, 150); } foe = MOBS.get(12); ally = STANDS.get(1).m; sheep = mob(EntityType.SHEEP, 8, 8, 30, 0); folk = mob(EntityType.VILLAGER, -8, 8, 30, 0); Skills.cost = 0; SkillNet.sent = 0; most = 0; }, () -> { int i = 0; for (Stand s : STANDS) { Mob m = MOBS.get(12 + i++ % 12); m.setHealth(150); s.target = m; if (tick % 20 == i) Skills.strike(s, m); } most = Math.max(most, Skills.works(l)); }, () -> { double ms = Skills.cost / 1e6 / 600; check("twelve Echoes with all their skills cost little", ms < 1.5, f(ms) + " ms a tick, " + f(SkillNet.sent / 30.0) + " packets a second, at most " + f(most) + " effects at once"); check("and hurt nobody else", wrong == 0 && sheep.getHealth() == 30 && folk.getHealth() == 30, "wrong " + f(wrong)); });
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        try {
            if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv); l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, srv); l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, srv);
                srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); alice = ShipTest.mock(srv, "Alice"); alice.setNoGravity(true); alice.teleportTo(l, O.x, Y + 1, O.z - 20, 0, 0); l.getChunkSource().move(alice); check("sixty Echoes with three skills each", Kit.all().size() == 60 && Kit.all().stream().allMatch(k -> k.skills.size() == 3 && k.skills.get(0).active()), Kit.all().size() + " kits"); String only = System.getProperty("endlessocean.skilltest.only", ""); actives(); passives(); rules(); voyage(); if (!only.isEmpty()) CASES.removeIf(c -> !c.name.contains(only)); return; }
            if (alice.connection != null) alice.connection.resetPosition(); if (wait > 0) { if (--wait == 0) { for (BlockPos p : BlockPos.betweenClosed(-30, Y - 1, -30, 30, Y + 8, 40)) l.setBlock(p, (p.getY() == Y - 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2 | 16); } return; }
            if (now == null) { if (CASES.isEmpty()) { wait = Integer.MAX_VALUE; clean(); System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); return; } now = CASES.poll(); left = now.ticks; now.setup.run(); tick = 0; }
            tick++; for (Stand s : List.copyOf(STANDS)) if (s.m.isAlive()) Skills.tick(s, s.target != null && s.target.isAlive() ? s.target : null); l.getChunkSource().move(alice); now.each.run(); if (--left <= 0) { Case c = now; now = null; c.check.run(); }
        } catch (Throwable t) { check(now == null ? "script" : now.name, false, "threw " + t); t.printStackTrace(); now = null; }
    }
    /** Counts the lamps that arrows leave. */
    static void saw(int kind) { if (kind == SkillNet.LAMP) lamps++; }
}
