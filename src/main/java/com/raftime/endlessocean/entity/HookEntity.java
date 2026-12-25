package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.boss.*;
import com.raftime.endlessocean.grapple.*;
import com.raftime.endlessocean.item.HookItem;
import com.raftime.endlessocean.ocean.Ocean;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

import java.util.*;

/** The thrown end of a hook and rope. It takes hold of things adrift and creatures, which are wound in, and bites into blocks of the world and of ships, which hold: then the thrower swings from it. */
public class HookEntity extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);
    /** The block it has bitten into and the spot from that block's corner, in the ship's own blocks when SHIP names one, so the hold moves with the ship. */
    private static final EntityDataAccessor<Optional<BlockPos>> BLOCK = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Optional<UUID>> SHIP = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Vector3f> SPOT = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.VECTOR3);
    /** Reach, winding speed and swing of this hook by the server's settings, which the thrower's game has to follow; and how much rope is out. */
    private static final EntityDataAccessor<Vector3f> RIG = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> ROPE = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.FLOAT);
    private static final Map<UUID, HookEntity> ACTIVE = new HashMap<>();
    /** Client side: hooks in the air or water, by the network id of whoever threw them. */
    private static final Map<Integer, HookEntity> CAST = new HashMap<>();
    /** Why a hold last came to an end, for the tests. */
    public static String why = "";
    private int tier, idle, blocked, high, rushed;
    private boolean landed, wasAbove; private Vec3 last, lastHold; private double falling;
    /** On the thrower's own game: rope out while it hangs loose, else 0. */
    public double mine = -1;
    /** Metal of the old temples: holds even where hooks are kept from biting into blocks by the settings. */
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
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(OWNER, -1); b.define(TARGET, -1); b.define(TIER, 0); b.define(BLOCK, Optional.empty()); b.define(SHIP, Optional.empty()); b.define(SPOT, new Vector3f()); b.define(RIG, new Vector3f(26, 0.55f, 0.028f)); b.define(ROPE, 0f); }
    public static HookEntity castBy(Entity e) { HookEntity h = CAST.get(e.getId()); return h == null || h.isRemoved() || h.level() != e.level() ? null : h; }
    public static void clearCast() { CAST.clear(); }
    public int tier() { return entityData.get(TIER); }
    public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
    public Entity target() { return level().getEntity(entityData.get(TARGET)); }
    public boolean held() { return entityData.get(BLOCK).isPresent(); }
    public Swing.Rig rig() { Vector3f r = entityData.get(RIG); return new Swing.Rig(r.x, r.y, r.z); }
    /** How far the rope hangs through for a line this long. */
    public double sag(double line) { double l = (mine >= 0 ? mine : entityData.get(ROPE)) - 0.9; /* measured from the chest, drawn from the hand */ return l <= line ? 0.02 : Math.min(3, Math.sqrt(3 * line * (l - line) / 8)); }
    /** The ship it holds on to, or null. */
    public SubLevel ship() { return entityData.get(SHIP).map(id -> Ships.byId(level(), id)).orElse(null); }
    /** The hold in the ship's own blocks, or in the world. Null while nothing is bitten. */
    public Vec3 hold() { return entityData.get(BLOCK).map(b -> new Vec3(b.getX() + (double) entityData.get(SPOT).x, b.getY() + (double) entityData.get(SPOT).y, b.getZ() + (double) entityData.get(SPOT).z)).orElse(null); }
    /** Where the hold is in the world now. Null when the ship is gone. */
    public Vec3 anchor() { Vec3 h = hold(); if (h == null || entityData.get(SHIP).isEmpty()) return h; SubLevel s = ship(); return s == null || s.isRemoved() ? null : Ships.toWorld(s.logicalPose(), h); }
    @Override public void lerpTo(double x, double y, double z, float yr, float xr, int steps) { if (!held()) super.lerpTo(x, y, z, yr, xr, steps); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }

    public void launch(ServerPlayer p, float power, int tier) {
        this.tier = tier; Swing.Rig k = Grapple.rig(tier);
        entityData.set(OWNER, p.getId()); entityData.set(TIER, tier); entityData.set(RIG, new Vector3f((float) k.reach(), (float) k.reel(), (float) k.swing()));
        setPos(p.getX(), p.getEyeY() - 0.1, p.getZ());
        // aimed from a deck, it leaves with the deck's own speed: what is under the crosshair is what it hits
        Vec3 deck = Vec3.ZERO; if (Ships.under(p) instanceof SubLevel s) { Vec3 q = p.position(); deck = q.subtract(Ships.toWorld(s.lastPose(), Ships.toLocal(s.logicalPose(), q))); if (deck.lengthSqr() > 4) deck = Vec3.ZERO; }
        setDeltaMovement(p.getLookAngle().scale((1.9 + 0.45 * tier) * (0.75 + 0.25 * power)).add(deck));
        ACTIVE.put(p.getUUID(), this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) { CAST.put(entityData.get(OWNER), this); Vec3 a = held() ? anchor() : null; if (a != null) setPos(a); return; }
        if (!(owner() instanceof ServerPlayer p) || !p.isAlive() || p.level() != level() || !(p.getMainHandItem().getItem() instanceof HookItem || p.getOffhandItem().getItem() instanceof HookItem)
                || !held() && distanceTo(p) > 64 + 12 * tier || idle > 2400) { discard(); return; }
        if (held()) { hang(p); return; }
        idle++;
        Entity t = target();
        if (entityData.get(TARGET) >= 0) {
            if (t == null || t.isRemoved() || t instanceof FloatingEntity n && n.isCaught()) { entityData.set(TARGET, -1); landed = true; }
            else { setPos(t.getX(), t.getY(0.6), t.getZ()); if (t instanceof FloatingEntity f) f.hooked = 5; return; }
        }
        Vec3 v = getDeltaMovement(), at = position();
        Ocean o = Ocean.of(level());
        double surf = o.isSeaColumn(level(), getX(), getZ()) ? o.surface(level(), getX(), getZ(), 0) : -1000; if (getY() <= surf && !landed && Ships.isDry(level(), at, 0)) surf = -1000; // below deck
        // the sea catches what falls into it. Thrown from under water it goes on up, until it is spent
        if (getY() > surf) wasAbove = true;
        if (getY() <= surf && (landed || wasAbove || v.lengthSqr() < 0.36)) { landed = true; v = new Vec3(v.x * 0.6, (surf - 0.05 - getY()) * 0.4, v.z * 0.6); }
        else if (getY() <= surf) v = v.scale(0.93);
        // straight as aimed within reach, so that the crosshair can be trusted, and down after that
        else v = landed || distanceTo(p) > rig().reach() * 0.9 || tickCount > 30 ? v.multiply(0.9, 0.97, 0.9).add(0, -0.06, 0) : v.add(0, -0.004, 0);
        BlockHitResult hit = level().clip(new ClipContext(at, at.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)); boolean wall = hit.getType() == HitResult.Type.BLOCK;
        SubLevel s = wall ? Ships.containing(level(), hit.getBlockPos()) : null; Vec3 end = !wall ? at.add(v) : s == null ? hit.getLocation() : Ships.toWorld(s.logicalPose(), hit.getLocation());
        if (grab(p, at, end)) return;
        if (wall && !landed && bite(p, hit, s, end)) return;
        // what does not hold it stops it
        if (wall) { v = Vec3.ZERO; landed = true; if (at.distanceToSqr(end) > 0.04) setPos(end.subtract(end.subtract(at).normalize().scale(0.15))); } else setPos(end);
        setDeltaMovement(v);
    }

    /** Whatever the line from here to there passes closest to the start. */
    private boolean grab(ServerPlayer p, Vec3 from, Vec3 to) {
        Entity best = null; double bd = 1e9;
        for (Entity e : level().getEntities(this, new AABB(from, to).inflate(1), e -> e != p && e.isAlive() && !e.isSpectator()
                && (e instanceof FloatingEntity f && !f.isCaught() || e instanceof ItemEntity || e instanceof LivingEntity || e instanceof net.neoforged.neoforge.entity.PartEntity<?>))) {
            AABB b = e.getBoundingBox().inflate(0.75); double d = tickCount > 1 && b.contains(from) ? 0 : b.clip(from, to).map(from::distanceToSqr).orElse(1e9);
            if (e instanceof net.neoforged.neoforge.entity.PartEntity<?> part) e = part.getParent();
            if (d < bd) { bd = d; best = e; }
        }
        if (best == null) return false;
        entityData.set(TARGET, best.getId()); setDeltaMovement(Vec3.ZERO); setPos(best.getX(), best.getY(0.6), best.getZ());
        level().playSound(null, getX(), getY(), getZ(), Reg.SOUND_HOOK_HIT.get(), SoundSource.PLAYERS, 0.8f, 1);
        return true;
    }

    /** Sinks into a block. The sealed End temple gives no hold: nobody climbs into it over its guardian. */
    private boolean bite(ServerPlayer p, BlockHitResult hit, SubLevel ship, Vec3 at) {
        BlockPos b = hit.getBlockPos(); BlockState st = level().getBlockState(b);
        if (!EOConfig.HOOK_GRAPPLE.get() && !st.is(HOLDS) || p.isPassenger() || ShipControl.station(p) != null || at.distanceTo(p.getEyePosition()) > rig().reach() + 0.5) return false;
        if (Temple.guards(level(), b)) { p.displayClientMessage(Component.translatable("endlessocean.hook.slips"), true); level().playSound(null, at.x, at.y, at.z, Reg.SOUND_HOOK_HIT.get(), SoundSource.PLAYERS, 0.7f, 0.7f); return false; }
        Vec3 l = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.06)).subtract(Vec3.atLowerCornerOf(b));
        entityData.set(SHIP, Optional.ofNullable(ship == null ? null : ship.getUniqueId())); entityData.set(SPOT, l.toVector3f()); entityData.set(ROPE, (float) at.distanceTo(p.getEyePosition())); entityData.set(BLOCK, Optional.of(b.immutable()));
        landed = true; idle = 0; setDeltaMovement(Vec3.ZERO); setPos(at); last = p.position(); lastHold = at; if (p.isFallFlying()) p.stopFallFlying();
        level().playSound(null, at.x, at.y, at.z, Reg.SOUND_HOOK_HIT.get(), SoundSource.PLAYERS, 1, 1.25f); ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 9, 0.1, 0.1, 0.1, 0.05);
        for (InteractionHand q : InteractionHand.values()) if (p.getItemInHand(q).getItem() instanceof HookItem) { p.getItemInHand(q).hurtAndBreak(1, p, LivingEntity.getSlotForHand(q)); break; }
        return true;
    }

    /** One tick with somebody on the rope. Their own game moves them; here is what a rope cannot do. */
    private void hang(ServerPlayer p) {
        Vec3 a = anchor(); BlockPos b = entityData.get(BLOCK).orElseThrow(); if (a == null || p.isPassenger() || p.isSleeping() || p.isSpectator() || ShipControl.station(p) != null || !level().isLoaded(b) || level().getBlockState(b).getCollisionShape(level(), b).isEmpty() || Temple.guards(level(), b)) { why = "nothing to hold on to"; discard(); return; }
        setPos(a); Vec3 g = p.position().add(0, 1.2, 0), way = p.position().subtract(last), rel = way.subtract(a.subtract(lastHold)); double d = g.distanceTo(a); last = p.position(); lastHold = a;
        // some room for a bad connection: a fast ship is a few blocks further on by the time word comes back
        if (d > rig().reach() + 9) { why = "too far, " + d; discard(); return; }
        if (tickCount % 4 == 0) {
            BlockHitResult h = level().clip(new ClipContext(p.getEyePosition(), a, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)); boolean shut = false;
            // a rope slips along canvas: one may swing round the masts
            if (h.getType() == HitResult.Type.BLOCK && !h.getBlockPos().equals(b) && !(level().getBlockState(h.getBlockPos()).getBlock() instanceof com.raftime.endlessocean.block.SailBlock)) { SubLevel s = Ships.containing(level(), h.getBlockPos()); shut = (s == null ? h.getLocation() : Ships.toWorld(s.logicalPose(), h.getLocation())).distanceTo(a) > 1.3; }
            blocked = shut ? blocked + 1 : 0; if (blocked > 4) { why = "line cut off by " + level().getBlockState(h.getBlockPos()); discard(); return; }
        }
        rushed = rel.length() > rig().top() * 1.6 + 1 ? rushed + 1 : Math.max(0, rushed - 1); if (rushed > 8) { why = "too fast, " + rel; discard(); return; }
        // nobody stands in the air above the hook for long; anywhere else a rope is reason enough to be there
        high = !p.onGround() && g.y > a.y + 2.5 && way.y > -0.04 ? high + 1 : Math.max(0, high - 2); if (high < 40) p.connection.clientIsFloating = false;
        // a landing is worth the speed it is made with, not the height of the whole swing
        falling = Math.max(-way.y, falling * 0.8); p.fallDistance = (float) Math.min(p.fallDistance, Swing.drop(falling));
    }
    /** Word from the thrower's game. */
    public void told(ServerPlayer p, float length, boolean over) {
        if (!held() || !Float.isFinite(length)) return; if (over) { why = "let go by the thrower " + position().distanceTo(p.position()) + " blocks away"; discard(); } else entityData.set(ROPE, (float) Mth.clamp(length, 0, rig().reach() + 2));
    }

    /** One tick of winding in. */
    public void reel(ServerPlayer p) {
        if (target() == null && !landed && !held()) return; // still on its way out: whoever keeps the button down wants to be pulled when it bites
        idle = 0;
        double speed = 0.30 + 0.09 * tier;
        Entity t = target();
        Vec3 to = p.position().add(0, 0.3, 0).subtract(t == null ? position() : t.position());
        double dist = to.length();
        if (tickCount % 8 == 0) level().playSound(null, p.blockPosition(), Reg.SOUND_REEL.get(), SoundSource.PLAYERS, 0.4f, 0.95f + random.nextFloat() * 0.1f);
        if (held()) return; // the thrower's own game does the rest
        if (t == null) {
            if (dist < 1.7) { discard(); return; }
            setPos(position().add(to.normalize().scale(speed * 1.6)));
            return;
        }
        if (t instanceof FloatingEntity f && f.reeledIn(p)) { discard(); return; }
        if (dist < 1.9) {
            if (t instanceof ItemEntity i) { i.setNoPickUpDelay(); i.playerTouch(p); discard(); return; }
            discard(); return;
        }
        Vec3 pull = to.normalize().scale(speed);
        if (Encounter.isBoss(t)) { t.push(pull.x * 0.04, 0, pull.z * 0.04); return; }
        if (t instanceof FloatingEntity f) { f.setDeltaMovement(pull.x, f.getDeltaMovement().y, pull.z); f.claimed = true; return; }
        t.setDeltaMovement(t.getDeltaMovement().scale(0.55).add(pull.x * 0.6, Math.max(-0.1, pull.y) * 0.6 + (t.isInWater() ? 0.04 : 0.02), pull.z * 0.6));
        t.hurtMarked = true; t.fallDistance = 0;
    }

    @Override public void remove(RemovalReason r) { if (!level().isClientSide && held() && owner() instanceof ServerPlayer p) Grapple.soften(p); super.remove(r); if (level().isClientSide) CAST.values().removeIf(h -> h == this); else ACTIVE.values().removeIf(h -> h == this); }
    @Override public void onClientRemoval() { CAST.values().removeIf(h -> h == this); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag t) {}
    @Override protected void readAdditionalSaveData(CompoundTag t) {}
}
