package com.raftime.endlessocean.echo;

import com.raftime.endlessocean.skill.*;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.entity.*;
import com.yuriscat.echowarrior.compat.entity.behavior.*;
import com.yuriscat.echowarrior.compat.item.*;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import java.util.*;

/**
 * Any one of our sixty as a warrior of the Echo Warrior mod: bound to a summoner, carrying its relic's level, traits and gear, obeying the
 * modes set in its window. Who it is comes from the relic. What it does in a fight is the skill package's business; when, and against whom, is decided here.
 */
public final class PirateEcho extends EquippedEchoMob1211 implements EchoWarriorEntity1211, Caster, Performer {
    private static final EntityDataAccessor<String> WHO = SynchedEntityData.defineId(PirateEcho.class, EntityDataSerializers.STRING), MOVE = SynchedEntityData.defineId(PirateEcho.class, EntityDataSerializers.STRING);
    /** A running number in the upper bits, so that the same movement can start again, and its length in ticks below. */
    private static final EntityDataAccessor<Integer> BEAT = SynchedEntityData.defineId(PirateEcho.class, EntityDataSerializers.INT);
    private static final int FORGET = 60;

    private UUID owner, summoner; private long generation, lastHeal, nextBlow, seenAt; private UUID seen, provoked; private long provokedAt;
    private ActivityMode activity = ActivityMode.FOLLOW; private AlertMode alert = AlertMode.PEACEFUL; private AssistMode assist = AssistMode.SAFE; private int skills = 7, level = 1; private Vec3 anchor = Vec3.ZERO; private String relicId = "";
    private CompoundTag waiting; private int moveStart, moveSeen = -1;

    PirateEcho(EntityType<? extends PathfinderMob> t, Level l) { super(t, l); setPersistenceRequired(); }
    PirateEcho become(String who) { entityData.set(WHO, who); Cast.Hero h = hero(); setCustomName(null); getAttribute(Attributes.MAX_HEALTH).setBaseValue(h.health()); getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(h.attack()); getAttribute(Attributes.ARMOR).setBaseValue(h.armor()); getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(h.speed()); getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(h.steady()); setHealth(getMaxHealth()); return this; }
    void belong(UUID who) { owner = who; }
    static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.2); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(WHO, Cast.ALL.get(0).id()); b.define(MOVE, ""); b.define(BEAT, 0); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this)); goalSelector.addGoal(1, new Chase()); goalSelector.addGoal(2, new EchoFollowOwner1211<>(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 7)); goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }
    /** Goes near enough for a blow or a shot, and no nearer. */
    private final class Chase extends Goal {
        private int look;
        Chase() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive() && !busy(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity t = getTarget(); if (t == null) return; getLookControl().setLookAt(t, 40, 40);
            if (within(t, Skills.reach(PirateEcho.this) * 0.85) && getSensing().hasLineOfSight(t)) { getNavigation().stop(); return; } if (--look <= 0) { look = 6 + random.nextInt(4); getNavigation().moveTo(t, 1.1); }
        }
    }

    // ---------------------------------------------------------------- who and what

    public Cast.Hero hero() { Cast.Hero h = Cast.of(entityData.get(WHO)); return h == null ? Cast.ALL.get(0) : h; }
    @Override public EchoHeroType1211 heroType() { return Heroes.type(hero()); }
    @Override public Component getTypeName() { return Component.translatable("endlessocean.echo." + hero().id() + ".name"); }
    @Override public LivingEntity livingEntity() { return this; }
    @Override public UUID getOwnerUUID() { return owner; }
    @Override public UUID getSummonerId() { return summoner; }
    @Override public long getBindingGeneration() { return generation; }
    @Override public void setBindingGeneration(long g) { generation = g; }
    @Override public AssistMode assistMode() { return assist; }
    @Override public void bindTo(Player p, UUID s) { owner = p.getUUID(); summoner = s; anchor = position(); }

    @Override public LivingEntity body() { return this; }
    @Override public String kit() { return hero().id(); }
    @Override public int rank() { return level; }
    @Override public LivingEntity master() { return getOwner(); }
    @Override public boolean enabled(int skill) { return (skills & 1 << skill) != 0; }
    @Override public boolean hit(LivingEntity t, DamageSource s, float amount) { if (com.raftime.endlessocean.crew.Crews.ghostly(t) && level() instanceof ServerLevel g) return com.raftime.endlessocean.crew.Rules.blow(g, this, t, amount); return level() instanceof ServerLevel l && strike(l, t, s, amount); } // the mod adds talents and accessories to every blow by itself
    @Override public void act(String move, int ticks) { entityData.set(MOVE, move); entityData.set(BEAT, (entityData.get(BEAT) >>> 10) + 1 << 10 | Math.min(1023, Math.max(1, ticks))); }

    private net.minecraft.core.BlockPos mast;
    /** The mast whose rope is being hauled on, in the world; null when no rope is. Such a hand keeps its face to it. */
    @Override public Vec3 hauling() { if (mast == null || !(level() instanceof ServerLevel l) || !move().equals("haul") || moveTime(0) >= moveTicks()) return null; Vec3 w = com.raftime.endlessocean.ship.Crew.world(l, mast); float y = net.minecraft.util.Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(w.z - getZ(), w.x - getX())) - 90, 12); setYRot(y); setYHeadRot(y); setYBodyRot(y); return w; }
    @Override public String duty() { return hero().duty(); }
    @Override public void pastime(net.minecraft.util.RandomSource r) { if (moveTime(0) < moveTicks() || r.nextInt(3) != 0) return; switch (duty()) { case "lookout" -> act("lookout", 140); case "sailor" -> { mast = null; var v = com.raftime.endlessocean.ship.Fleet.under(this); if (v != null && level() instanceof ServerLevel l) { double least = 5; for (var q : v.sails) { Vec3 w = com.raftime.endlessocean.ship.Crew.world(l, q); double d = Math.hypot(w.x - getX(), w.z - getZ()); if (d > 0.9 && d < least) { least = d; mast = q; } } } act(mast == null ? "lookout" : "haul", 132); } case "repairer" -> act("mend", 72); case "gunner" -> act("signal", 24); default -> act("guard", 40); } }

    // ---- what the renderer asks
    @Override public String who() { return hero().id(); }
    @Override public String move() { return entityData.get(MOVE); }
    @Override public int moveTicks() { return entityData.get(BEAT) & 1023; }
    @Override public float moveTime(float partial) { return tickCount + partial - moveStart; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> k) { super.onSyncedDataUpdated(k); if (BEAT.equals(k) && entityData.get(BEAT) != moveSeen) { moveSeen = entityData.get(BEAT); moveStart = tickCount; } }

    private float up, upBefore; private static final Set<String> CALM = Set.of("", "hurt", "read", "play", "sing"), WORK = Set.of("wheel", "fire", "mend", "lookout", "haul"); private float busyHands, busyBefore; private String work = "";
    @Override public String work() { return work; }
    @Override public float working(float partial) { return net.minecraft.util.Mth.lerp(partial, busyBefore, busyHands); }
    @Override public float raised(float partial) { return net.minecraft.util.Mth.lerp(partial, upBefore, up); }
    private void stance() { boolean on = moveTime(0) < moveTicks(), works = on && WORK.contains(move()), acts = on && !works && !CALM.contains(move()); if (works) work = move(); busyBefore = busyHands; busyHands = Math.clamp(busyHands + (works ? 0.2f : acts ? -0.5f : -0.15f), 0, 1); upBefore = up; up = Math.clamp(up + (acts ? 0.34f : isAggressive() ? 0.2f : -0.1f), 0, 1); }
    /** A body that acts looks where its deed goes. */
    private void face(LivingEntity t) { float y = (float) Math.toDegrees(Math.atan2(t.getZ() - getZ(), t.getX() - getX())) - 90; y = net.minecraft.util.Mth.approachDegrees(getYRot(), y, 24); setYRot(y); setYHeadRot(y); setYBodyRot(y); }

    // ---------------------------------------------------------------- every tick

    private boolean busy() { return Skills.busy(this) || Skills.held(this); }
    @Override public void aiStep() {
        // the mod's own record decides whether this body still belongs to its summoner
        if (level() instanceof ServerLevel l && !EchoBindingSystem1211.validateAndSnapshot(this, l)) { discard(); return; }
        super.aiStep(); if (level().isClientSide) { stance(); if (up > 0.6f && moveTime(0) < moveTicks() && !isPassenger()) yBodyRot = net.minecraft.util.Mth.approachDegrees(yBodyRot, yHeadRot, 24); }
        if (!(level() instanceof ServerLevel l) || !isAlive()) return;
        if (waiting != null) { Skills.load(this, waiting); waiting = null; }
        LivingEntity o = getOwner(); if (o instanceof Player p && (!p.isAlive() || p.isSpectator() || p.level() != l)) o = null;
        if (tickCount % 20 == 0) { ItemStack r = activeRelic(); if (!r.isEmpty()) applyRelicState(r, false); }
        if (tickCount % 5 == 0 && !busy() && !working()) { LivingEntity t = choose(l, o); if (t != getTarget()) setTarget(t); if (t == null) seen = null; }
        boundary(); LivingEntity t = getTarget(); if (isAggressive() != (t != null)) setAggressive(t != null); Skills.tick(this, t); fight(l, t); if (t != null && Skills.busy(this) && !Skills.held(this)) face(t);
        if (!working()) { EchoActivityMovement1211.tick(l, this, activity, anchor, t != null || busy()); if (o != null && shouldFollowOwner()) EchoWaterSafety1211.tick(l, this, o, true); }
        heal(l); if (tickCount % 5 == 0) Heroes.gauge(relicId, Skills.cooldown(this, 0));
    }
    /** A hand of a ship has its orders from the crew. */
    private boolean working() { return com.raftime.endlessocean.crew.Crews.onDuty(this); }
    public boolean within(LivingEntity t, double reach) { return getBoundingBox().inflate(reach, Math.max(1, reach * 0.6), reach).intersects(t.getBoundingBox()) && distanceTo(t) <= reach + (getBbWidth() + t.getBbWidth()) / 2 + 0.3; }
    private void fight(ServerLevel l, LivingEntity t) {
        if (t == null || busy() || working() || l.getGameTime() < nextBlow || !canAttack(t) || !within(t, Skills.reach(this)) || !getSensing().hasLineOfSight(t)) return;
        ItemStack r = activeRelic(); int pace = r.isEmpty() ? hero().interval() : EchoTalentSystem1211.attackIntervalTicks(this, r); beginStrike(); Skills.strike(this, t); nextBlow = l.getGameTime() + Skills.pace(this, pace);
    }
    @Override public boolean doHurtTarget(Entity e) { return e instanceof LivingEntity t && canAttack(t) && Skills.strike(this, t); }

    /** Whom to fight: whoever hurt us or our owner, then whom the owner fights, then whom we were at, then, if told to be watchful, what is near. */
    private LivingEntity choose(ServerLevel l, LivingEntity o) {
        long now = l.getGameTime(); LivingEntity a = EchoCombatState1211.lastHostileAttacker(this);
        if (a != null && recent(this, getLastHurtByMobTimestamp()) && mayFight(a)) { provoke(a, now); return see(a, now); }
        if (alert == AlertMode.PEACEFUL && o == null) return null;
        if (o != null) {
            LivingEntity b = EchoCombatState1211.lastHostileAttacker(o); if (b != null && recent(o, o.getLastHurtByMobTimestamp()) && mayFight(b)) { provoke(b, now); return see(b, now); }
            if (EchoAssistPolicy1211.followsOwner(this)) { LivingEntity c = EchoCombatState1211.lastHostileTarget(o); if (c != null && recent(o, o.getLastHurtMobTimestamp()) && mayFight(c)) { provoke(c, now); return see(c, now); } }
        }
        LivingEntity t = getTarget(); if (t != null && mayFight(t) && calm(t, now) && (getSensing().hasLineOfSight(t) ? see(t, now) != null : t.getUUID().equals(seen) && now - seenAt < FORGET)) return t;
        if (alert != AlertMode.AGGRESSIVE) return null;
        double r = EchoAccessorySystem1211.proactiveRange(this, heroType().baseSight(), activity == ActivityMode.WAIT); AABB at = (activity == ActivityMode.WAIT ? new AABB(anchor, anchor) : getBoundingBox()).inflate(r, 4, r);
        LivingEntity best = l.getEntitiesOfClass(Mob.class, at, m -> m instanceof Enemy && mayFight(m) && calm(m, now) && getSensing().hasLineOfSight(m)).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null); return best == null ? null : see(best, now);
    }
    private static boolean recent(LivingEntity e, int stamp) { return e.tickCount - stamp < 100; }
    private void provoke(LivingEntity e, long now) { provoked = e.getUUID(); provokedAt = now; }
    /** Creepers are left alone until they have been drawn into a fight. */
    private boolean calm(LivingEntity e, long now) { return !(e instanceof Creeper) || e.getUUID().equals(provoked) && now - provokedAt < 200; }
    private LivingEntity see(LivingEntity e, long now) { seen = e.getUUID(); seenAt = now; return e; }
    private boolean mayFight(LivingEntity e) { return e != null && e.isAlive() && e.level() == level() && distanceToSqr(e) < 1024 && canAttack(e) && (activity != ActivityMode.WAIT || e.position().distanceToSqr(anchor) < 64) && (activity != ActivityMode.WANDER || e.position().distanceToSqr(anchor) < 256); }
    private void boundary() { LivingEntity t = getTarget(); if (t == null || working()) return; double r = activity == ActivityMode.WAIT ? 8 : activity == ActivityMode.WANDER ? 24 : 32; Vec3 c = activity == ActivityMode.FOLLOW ? position() : anchor; if (t.position().distanceToSqr(c) > r * r) setTarget(null); }

    @Override public boolean canAttack(LivingEntity e) {
        if (e == this || !EchoAssistPolicy1211.allowsTarget(this, e)) return false; LivingEntity o = getOwner(); if (e == o || isAlliedTo(e) || o != null && o.isAlliedTo(e) || e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (owner != null && e instanceof OwnableEntity q && owner.equals(q.getOwnerUUID())) return false; return super.canAttack(e);
    }
    @Override public boolean isAlliedTo(Entity e) { if (owner != null && (e.getUUID().equals(owner) || e instanceof OwnableEntity q && owner.equals(q.getOwnerUUID()))) return true; LivingEntity o = getOwner(); return o != null && o != e && o.isAlliedTo(e) || super.isAlliedTo(e); }
    @Override public boolean hurt(DamageSource s, float amount) {
        if (!(level() instanceof ServerLevel l)) return super.hurt(s, amount); float before = getHealth(); boolean hit = super.hurt(s, amount); if (!hit || !isAlive()) return hit;
        if (s.getEntity() instanceof LivingEntity a && mayFight(a)) provoke(a, l.getGameTime()); if (!busy() && moveTime(0) > moveTicks()) act("hurt", 8); reflectModuleMeleeDamage(l, s, before - getHealth()); return true;
    }
    private void heal(ServerLevel l) {
        long now = l.getGameTime(); if (getTarget() != null) EchoCombatState1211.of(this).markCombat(tickCount); if (now % 10 != 0 || getHealth() >= getMaxHealth() || getTarget() != null || busy() || summoner == null || !Heroes.rested(this, now, lastHeal)) return; ItemStack r = activeRelic(); if (r.isEmpty()) return;
        if (EchoBindingSystem1211.tryNaturalHealing(l, summoner, this, r)) { lastHeal = now; l.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1, getZ(), 2, 0.2, 0.4, 0.2, 0); }
    }

    // ---------------------------------------------------------------- the relic, coming and going

    @Override public void applyRelicState(ItemStack relic, boolean full) {
        if (relic.isEmpty()) return; Cast.Hero h = Heroes.of(relic); if (h != null && !h.id().equals(entityData.get(WHO))) entityData.set(WHO, h.id()); relicId = EchoRelicState1211.relicId(relic); level = EchoRelicProgress1211.level(relic);
        ActivityMode a = activity; AlertMode b = alert; AssistMode c = assist; activity = EchoRelicState1211.activityMode(relic); alert = EchoRelicState1211.alertMode(relic); assist = EchoRelicState1211.assistMode(relic); skills = EchoRelicState1211.enabledSkills(relic);
        if (a != activity || b != alert || c != assist) { setTarget(null); seen = null; } if (a != activity) { EchoActivityMovement1211.reset(this); if (activity != ActivityMode.FOLLOW) anchor = position(); }
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(EchoRelicState1211.maximumHealth(relic)); getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(EchoRelicState1211.attackDamage(relic)); getAttribute(Attributes.ARMOR).setBaseValue(EchoRelicState1211.armor(relic)); getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(EchoRelicState1211.movementSpeed(relic)); getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(EchoRelicState1211.knockbackResistance(relic));
        applyModuleState(); if (full || getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }
    @Override public void recallTo(Player p) { EchoSafeTeleport1211.teleportBesideOwner(this, p); }
    @Override public void dismiss() { if (isRemoved()) return; if (level() instanceof ServerLevel l) { l.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1, getZ(), 24, 0.35, 0.7, 0.35, 0.02); l.playSound(null, blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.6f, 0.8f); } discard(); }
    @Override public void remove(RemovalReason r) { if (level() instanceof ServerLevel) Skills.gone(this); super.remove(r); }
    /** Rest of the skills, kept by the summoner while its Echo is away. */
    @Override public void writeMigrationState(CompoundTag t) { CompoundTag s = new CompoundTag(); Skills.save(this, s); t.put("SeaSkills", s); }
    @Override public void readMigrationState(CompoundTag t) { if (t.contains("SeaSkills")) waiting = t.getCompound("SeaSkills").copy(); }

    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t); t.putString("Who", entityData.get(WHO)); if (owner != null) t.putUUID("EchoOwner", owner); if (summoner != null) t.putString("SummonerUuid", summoner.toString()); t.putLong("BindingGeneration", generation); t.putInt("ActivityMode", activity.ordinal()); t.putInt("AlertMode", alert.ordinal()); t.putInt("AssistMode", assist.ordinal()); t.putInt("EnabledSkills", skills); t.putInt("EchoLevel", level);
        t.putDouble("AnchorX", anchor.x); t.putDouble("AnchorY", anchor.y); t.putDouble("AnchorZ", anchor.z); t.putLong("LastNaturalHealAt", lastHeal); writeMigrationState(t);
    }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t); if (Cast.of(t.getString("Who")) != null) entityData.set(WHO, t.getString("Who")); owner = t.hasUUID("EchoOwner") ? t.getUUID("EchoOwner") : null; try { summoner = UUID.fromString(t.getString("SummonerUuid")); } catch (IllegalArgumentException e) { summoner = null; } generation = t.getLong("BindingGeneration");
        activity = ActivityMode.byOrdinal(t.getInt("ActivityMode")); alert = AlertMode.byOrdinal(t.getInt("AlertMode")); assist = AssistMode.byOrdinal(t.getInt("AssistMode")); if (t.contains("EnabledSkills")) skills = t.getInt("EnabledSkills"); level = Math.max(1, t.getInt("EchoLevel")); anchor = t.contains("AnchorX") ? new Vec3(t.getDouble("AnchorX"), t.getDouble("AnchorY"), t.getDouble("AnchorZ")) : position(); lastHeal = t.getLong("LastNaturalHealAt"); readMigrationState(t);
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
}
