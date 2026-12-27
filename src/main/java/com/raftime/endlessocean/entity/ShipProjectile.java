package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.crew.Rules;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.*;

import java.util.*;

/** Every round fired by a mounted weapon. */
public class ShipProjectile extends Entity {
    private static final EntityDataAccessor<Integer> TYPE = SynchedEntityData.defineId(ShipProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(ShipProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> FROM = SynchedEntityData.defineId(ShipProjectile.class, EntityDataSerializers.BLOCK_POS);
    private UUID ownerId; /** What the cannon papers of her ship give, as they were when it was fired. */ private float force = 1; private double travelled; private int holdTicks; private final Set<Integer> pierced = new HashSet<>();

    public ShipProjectile(EntityType<?> t, Level l) { super(t, l); noPhysics = true; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(TYPE, 0); b.define(HELD, -1); b.define(FROM, BlockPos.ZERO); }
    public AmmoType ammo() { return AmmoType.values()[Math.floorMod(entityData.get(TYPE), AmmoType.values().length)]; }
    public BlockPos from() { return entityData.get(FROM); }
    public Entity held() { return level().getEntity(entityData.get(HELD)); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 200 * 200; }

    public void launch(LivingEntity who, AmmoType a, Vec3 pos, Vec3 v, BlockPos from) {
        ownerId = who == null ? null : who.getUUID(); entityData.set(TYPE, a.ordinal()); entityData.set(FROM, from.immutable());
        setPos(pos); setDeltaMovement(v); aim(v); force = (float) Upgrades.factor(source(), Upgrades.Kind.CANNON);
        yRotO = getYRot(); xRotO = getXRot();
    }

    private void aim(Vec3 v) {
        setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
        setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
    }

    private LivingEntity owner() { return ownerId != null && level() instanceof ServerLevel l && l.getEntity(ownerId) instanceof LivingEntity e ? e : null; }
    /** The ship this was fired from, or null for a weapon on land. */
    private Vessel source() { return level() instanceof ServerLevel l ? Fleet.at(l, from()) : null; }
    private ShipDurability.Cause cause() { Vessel v = source(); return v != null && v.kind == Vessel.Kind.GHOST ? ShipDurability.Cause.CREATURE : ShipDurability.Cause.PLAYER; }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        WeaponKind k = ammo().weapon;
        if (level().isClientSide) {
            if (entityData.get(HELD) < 0) { setPos(position().add(v)); setDeltaMovement(v.add(0, -k.gravity, 0)); aim(v); if (k == WeaponKind.CANNON) level().addParticle(ammo() == AmmoType.INCENDIARY_SHOT ? ParticleTypes.FLAME : ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0); }
            return;
        }
        if (entityData.get(HELD) >= 0) { tether(); return; }
        ServerLevel sl = (ServerLevel) level();
        Vec3 a = position(), b = a.add(v);
        BlockHitResult block = sl.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        // the muzzle may start inside the weapon or the rail in front of it
        if (block.getType() == HitResult.Type.BLOCK && tickCount <= 2 && Ships.worldCenter(sl, block.getBlockPos()).distanceTo(Ships.worldCenter(sl, from())) < 1.8) block = null;
        Vec3 stop = block == null || block.getType() == HitResult.Type.MISS ? b : block.getLocation();
        if (block != null && block.getType() != HitResult.Type.MISS) stop = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(sl, stop);
        LivingEntity own = owner();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sl, this, a, stop, new AABB(a, stop).inflate(1.0),
                e -> e.isPickable() && e.isAlive() && !(e instanceof ShipProjectile) && !(e == own && tickCount < 5) && !pierced.contains(e.getId()) && !pierced.contains(root(e).getId()), 0.35f);
        if (hit != null) { setPos(hit.getLocation()); if (strike(sl, hit.getEntity(), own)) return; }
        else if (block != null && block.getType() == HitResult.Type.BLOCK) { setPos(stop); land(sl, block.getBlockPos(), own); return; }
        Ocean o = Ocean.of(sl);
        if (o.isSeaColumn(sl, b.x, b.z)) {
            double s = o.surface(sl, b.x, b.z, 0);
            if (a.y > s && b.y <= s) splash(sl, new Vec3(b.x, s, b.z));
            if (b.y < s) v = v.scale(k == WeaponKind.CANNON ? 0.8 : 0.93);
        }
        travelled += v.length();
        setPos(b); setDeltaMovement(v.add(0, -k.gravity, 0)); aim(v);
        if (travelled > k.range || tickCount > 200) { if (explosive()) boom(sl, own, null); discard(); }
    }

    private boolean explosive() { return ammo() == AmmoType.EXPLOSIVE_SHOT || ammo() == AmmoType.EXPLOSIVE_BOLT; }

    private void splash(ServerLevel sl, Vec3 p) {
        sl.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 0.2, p.z, 60, 0.5, 0.4, 0.5, 0.4);
        sl.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 0.8, p.z, 10, 0.25, 0.8, 0.25, 0.03);
        sl.playSound(null, p.x, p.y, p.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.BLOCKS, 1.6f, 0.8f);
    }

    /** The whole creature behind one of its hit boxes. */
    private static Entity root(Entity e) { return e instanceof net.neoforged.neoforge.entity.PartEntity<?> p ? p.getParent() : e; }

    /** Returns true when the projectile is spent. */
    private boolean strike(ServerLevel sl, Entity e, LivingEntity own) {
        Entity root = root(e);
        pierced.add(e.getId()); pierced.add(root.getId());
        // Cataclysm voids damage by distance to the attacker; ship guns outrange that rule, so the boss sees the shot alone
        DamageSource src = sl.damageSources().source(Reg.SHIP_WEAPON, this, Encounter.isBoss(root) ? null : own);
        if (ammo() == AmmoType.SCATTER_SHOT) root.invulnerableTime = 0;
        boolean hurt = e.hurt(src, ammo().weapon.damage() * ammo().scale * force);
        if (hurt && Encounter.isBoss(root) && own instanceof ServerPlayer gunner) Encounter.noteDamage(gunner, ammo().weapon.damage() * ammo().scale * force);
        if (ammo() == AmmoType.INCENDIARY_SHOT) root.igniteForSeconds(8);
        if (explosive()) { boom(sl, own, root); discard(); return true; }
        if (ammo().weapon == WeaponKind.HARPOON) {
            if (Encounter.isBoss(root)) Encounter.harpooned(sl, root, ammo() == AmmoType.REINFORCED_HARPOON);
            entityData.set(HELD, root.getId()); setDeltaMovement(Vec3.ZERO); holdTicks = ammo() == AmmoType.REINFORCED_HARPOON ? 120 : 70;
            return true;
        }
        if (ammo() == AmmoType.PIERCING_BOLT && pierced.size() < 8) return false;
        discard();
        return true;
    }

    /** A harpoon that found its mark hauls the target toward the launcher. */
    private void tether() {
        Entity t = held();
        ServerLevel sl = (ServerLevel) level();
        if (t == null || !t.isAlive() || holdTicks-- <= 0 || !(sl.getBlockState(from()).getBlock() instanceof com.raftime.endlessocean.block.WeaponBlock)) { discard(); return; }
        setPos(t.getX(), t.getY(0.5), t.getZ());
        Vec3 to = Ships.worldCenter(sl, from()).subtract(t.position());
        if (to.length() < 3) { discard(); return; }
        Vec3 pull = to.normalize().scale(ammo() == AmmoType.REINFORCED_HARPOON ? 0.5 : 0.36);
        if (Encounter.isBoss(t)) t.push(pull.x * 0.05, 0, pull.z * 0.05);
        else if (t instanceof FloatingEntity f) f.setDeltaMovement(pull.x, f.getDeltaMovement().y, pull.z);
        else if (t.getBbWidth() < 3) { t.setDeltaMovement(t.getDeltaMovement().scale(0.5).add(pull.scale(0.6)).add(0, 0.04, 0)); t.hurtMarked = true; t.fallDistance = 0; }
    }

    private void land(ServerLevel sl, BlockPos pos, LivingEntity own) {
        SubLevel sub = Ships.containing(sl, pos);
        float dmg = ammo().weapon.damage() * ammo().scale * force * com.raftime.endlessocean.crew.Raiders.force(source());
        if (explosive()) boom(sl, own, null);
        else if (sub != null && Rules.mayHit(sl, source(), Fleet.of(sub))) { Diplomacy.wrong(sl, Fleet.of(sub), source()); if (Fleet.of(sub) instanceof Vessel t && t.kind == Vessel.Kind.GHOST) ShipDurability.blast(sl, sub, position(), 1.7, dmg * 2, 6, cause()); else ShipDurability.damage(sl, pos, dmg * 2, cause()); }
        if (ammo() == AmmoType.INCENDIARY_SHOT && Rules.mayHit(sl, source(), Fleet.of(sub)) && ShipDurability.mayHarm(Fleet.of(sub), cause())) for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 1, 1)))
            if (sl.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(sl, p, net.minecraft.core.Direction.UP)) sl.setBlock(p, BaseFireBlock.getState(sl, p), 11);
        sl.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0.2);
        sl.playSound(null, getX(), getY(), getZ(), Reg.SOUND_CRASH.get(), SoundSource.BLOCKS, 0.8f, 1.3f);
        discard();
    }

    private void boom(ServerLevel sl, LivingEntity own, Entity direct) {
        double r = 3.5; float dmg = ammo().weapon.damage() * 0.7f * force;
        DamageSource src = sl.damageSources().source(Reg.SHIP_WEAPON, this, own);
        for (Entity e : sl.getEntities(this, getBoundingBox().inflate(r), x -> x != direct && x.isAlive())) {
            double d = e.position().distanceTo(position());
            if (d < r) e.hurt(src, (float) (dmg * (1 - d / r)));
        }
        SubLevel sub = Ships.over(sl, position());
        if (sub != null) { if (Rules.mayHit(sl, source(), Fleet.of(sub))) { Diplomacy.wrong(sl, Fleet.of(sub), source()); ShipDurability.blast(sl, sub, position(), 2.6, dmg * 3 * com.raftime.endlessocean.crew.Raiders.force(source()), 14, cause()); } }
        else if (!Ocean.of(sl).isSeaColumn(sl, getX(), getZ())) sl.explode(this, src, null, position(), 2f, false, Level.ExplosionInteraction.TNT);
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 4, 0.8, 0.8, 0.8, 0);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.5f, 1.1f);
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}
