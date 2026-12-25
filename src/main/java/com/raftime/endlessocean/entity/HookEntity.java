package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.boss.Encounter;
import com.raftime.endlessocean.item.HookItem;
import com.raftime.endlessocean.ocean.Ocean;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

import java.util.*;

/** The thrown end of a hook and rope. */
public class HookEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    private static final Map<UUID, HookEntity> ACTIVE = new HashMap<>();
    /** Client side: hooks in the air or water, by the network id of whoever threw them. */
    private static final Map<Integer, HookEntity> CAST = new HashMap<>();
    private int tier, idle;
    private boolean landed, held;
    /** Metal of the old temples: the only blocks a hook bites into. Reeling then pulls the thrower instead. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> HOLDS = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("endlessocean", "hook_holds"));

    public HookEntity(EntityType<?> t, Level l) { super(t, l); }
    public static HookEntity of(Player p) {
        HookEntity h = ACTIVE.get(p.getUUID());
        if (h == null) return null;
        if (h.isRemoved()) { ACTIVE.remove(p.getUUID()); return null; }
        // left behind in another dimension, where it may no longer tick to notice
        if (h.level() != p.level()) { h.discard(); return null; }
        return h;
    }
    public static void clear() { ACTIVE.clear(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(OWNER, -1); b.define(TARGET, -1); b.define(TIER, 0); }
    public static HookEntity castBy(Entity e) { HookEntity h = CAST.get(e.getId()); return h == null || h.isRemoved() || h.level() != e.level() ? null : h; }
    public static void clearCast() { CAST.clear(); }
    public int tier() { return entityData.get(TIER); }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
    public Entity target() { return level().getEntity(entityData.get(TARGET)); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }

    public void launch(ServerPlayer p, float power, int tier) {
        this.tier = tier;
        entityData.set(OWNER, p.getId()); entityData.set(TIER, tier);
        setPos(p.getX(), p.getEyeY() - 0.2, p.getZ());
        setDeltaMovement(p.getLookAngle().scale(0.45 + power * (1.15 + 0.2 * tier)).add(0, 0.08, 0));
        ACTIVE.put(p.getUUID(), this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) { CAST.put(entityData.get(OWNER), this); return; }
        if (!(owner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level() || !(p.getMainHandItem().getItem() instanceof HookItem || p.getOffhandItem().getItem() instanceof HookItem)
                || distanceTo(p) > 40 + 12 * tier || idle > 2400) { discard(); return; }
        idle++;
        Entity t = target();
        if (entityData.get(TARGET) >= 0) {
            if (t == null || t.isRemoved() || t instanceof FloatingEntity n && n.isCaught()) { entityData.set(TARGET, -1); landed = true; }
            else { setPos(t.getX(), t.getY(0.6), t.getZ()); if (t instanceof FloatingEntity f) f.hooked = 5; return; }
        }
        if (held) { setDeltaMovement(Vec3.ZERO); return; }
        Vec3 v = getDeltaMovement();
        Ocean o = Ocean.of(level());
        double surf = o.isSeaColumn(level(), getX(), getZ()) ? o.surface(level(), getX(), getZ(), 0) : -1000;
        if (getY() <= surf) { landed = true; v = new Vec3(v.x * 0.6, (surf - 0.05 - getY()) * 0.4, v.z * 0.6); }
        else v = v.scale(0.985).add(0, -0.045, 0);
        HitResult hit = level().clip(new ClipContext(position(), position().add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK && level().getBlockState(b.getBlockPos()).is(HOLDS)) { held = landed = true; setPos(hit.getLocation()); setDeltaMovement(Vec3.ZERO); level().playSound(null, getX(), getY(), getZ(), Reg.SOUND_HOOK_HIT.get(), SoundSource.PLAYERS, 1, 1.3f); return; }
        // other terrain never holds the hook, it only stops it
        if (hit.getType() != HitResult.Type.MISS && tickCount > 1) { v = Vec3.ZERO; landed = true; } else setPos(position().add(v));
        setDeltaMovement(v);
        grab(p, v);
    }

    private void grab(ServerPlayer p, Vec3 v) {
        Entity best = null; double bd = 1e9;
        for (Entity e : level().getEntities(this, getBoundingBox().expandTowards(v.scale(-1)).inflate(0.65), e -> e != p && e.isAlive() && !e.isSpectator()
                && (e instanceof FloatingEntity f && !f.isCaught() || e instanceof ItemEntity || e instanceof LivingEntity || e instanceof net.neoforged.neoforge.entity.PartEntity<?>))) {
            if (e instanceof net.neoforged.neoforge.entity.PartEntity<?> part) e = part.getParent();
            double d = e.distanceToSqr(this);
            if (d < bd) { bd = d; best = e; }
        }
        if (best == null) return;
        entityData.set(TARGET, best.getId()); setDeltaMovement(Vec3.ZERO);
        level().playSound(null, getX(), getY(), getZ(), Reg.SOUND_HOOK_HIT.get(), SoundSource.PLAYERS, 0.8f, 1);
    }

    /** One tick of winding in. */
    public void reel(ServerPlayer p) {
        idle = 0;
        double speed = 0.30 + 0.09 * tier;
        Entity t = target();
        Vec3 to = p.position().add(0, 0.3, 0).subtract(t == null ? position() : t.position());
        double dist = to.length();
        if (tickCount % 8 == 0) level().playSound(null, p.blockPosition(), Reg.SOUND_REEL.get(), SoundSource.PLAYERS, 0.4f, 0.95f + random.nextFloat() * 0.1f);
        if (held) {
            if (dist < 2.4) { p.setDeltaMovement(p.getDeltaMovement().x * .4, .42, p.getDeltaMovement().z * .4); p.hurtMarked = true; discard(); return; } // a last hop over the edge
            p.setDeltaMovement(p.getDeltaMovement().scale(.72).add(to.normalize().scale(-(.17 + .05 * tier)))); p.hurtMarked = true; p.fallDistance = 0; return;
        }
        if (t == null) {
            if (dist < 1.7) { discard(); return; }
            setPos(position().add(to.normalize().scale(speed * 1.6)));
            return;
        }
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        boolean arrived = dist < 1.9 || t instanceof FloatingEntity f && (flat < 3.6 && f.horizontalCollision || flat < 1.2); // against the hull, or straight below a high deck
        if (arrived) {
            if (t instanceof FloatingContainer c) { c.collectInto(p); discard(); return; }
            if (t instanceof DebrisEntity d) { d.give(p); discard(); return; }
            if (t instanceof ItemEntity i) { i.setNoPickUpDelay(); i.playerTouch(p); discard(); return; }
            if (dist < 1.9) { discard(); return; }
        }
        Vec3 pull = to.normalize().scale(speed);
        if (Encounter.isBoss(t)) { t.push(pull.x * 0.04, 0, pull.z * 0.04); return; }
        if (t instanceof FloatingEntity f) { f.setDeltaMovement(pull.x, f.getDeltaMovement().y, pull.z); f.claimed = true; return; }
        t.setDeltaMovement(t.getDeltaMovement().scale(0.55).add(pull.x * 0.6, Math.max(-0.1, pull.y) * 0.6 + (t.isInWater() ? 0.04 : 0.02), pull.z * 0.6));
        t.hurtMarked = true; t.fallDistance = 0;
    }

    @Override public void remove(RemovalReason r) { super.remove(r); if (level().isClientSide) CAST.values().removeIf(h -> h == this); else ACTIVE.values().removeIf(h -> h == this); }
    @Override public void onClientRemoval() { CAST.values().removeIf(h -> h == this); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}
