package com.raftime.endlessocean.block;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.entity.ShipProjectile;
import com.raftime.endlessocean.item.AmmoItem;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A mounted weapon. The loaded round lives here, so leaving, dying or disconnecting can never spend ammunition twice. */
public class WeaponBlockEntity extends SyncedBlockEntity implements net.minecraft.world.Clearable {
    public ItemStack loaded = ItemStack.EMPTY;
    public int reload;
    /** Aim in the space of the vessel the weapon stands on. */
    public float yaw, pitch;
    public long firedAt = -1000;
    public float shownYaw = Float.NaN, shownPitch;
    private int sinceSync;
    /** Aim last sent to clients. Measuring from here keeps the barrel honest during slow, careful aiming too. */
    private float sentYaw, sentPitch;

    public WeaponBlockEntity(BlockPos p, BlockState s) { super(Reg.WEAPON_BE.get(), p, s); yaw = s.hasProperty(WeaponBlock.FACING) ? s.getValue(WeaponBlock.FACING).toYRot() : 0; }
    public WeaponKind kind() { return ((WeaponBlock) getBlockState().getBlock()).kind; }

    /** Sable moves blocks by copying them and clearing the original, which would otherwise drop its round a second time. */
    @Override public void clearContent() { loaded = ItemStack.EMPTY; }

    // ---- served by crew that are no players
    private long readyAt;
    public boolean ready(long now) { return !loaded.isEmpty() && now >= readyAt; }
    /** Seats one round out of the stack. It can be fired once the usual reload time has passed. */
    public boolean seat(ServerLevel sl, ItemStack from) {
        if (!loaded.isEmpty() || !(from.getItem() instanceof AmmoItem a) || a.type.weapon != kind()) return false;
        loaded = from.split(1); readyAt = sl.getGameTime() + kind().reload(); sync();
        Vec3 w = Ships.worldCenter(sl, worldPosition); sl.playSound(null, w.x, w.y, w.z, Reg.SOUND_RELOAD.get(), SoundSource.BLOCKS, 0.8f, 1f); return true;
    }
    /** Fires at a point of the world if it is loaded, ready and inside the weapon's arc. The gunner is whoever the hit counts for. */
    public boolean fireAt(ServerLevel sl, net.minecraft.world.entity.LivingEntity gunner, Vec3 target) {
        if (!ready(sl.getGameTime()) || ShipControl.operator(sl, worldPosition) != null) return false;
        Vec3 aim = lead(sl, target); float pitch = (float) -Math.toDegrees(Math.asin(net.minecraft.util.Mth.clamp(aim.y, -1, 1))); if (pitch < -kind().up || pitch > -kind().down) return false;
        SubLevel sub = Ships.containing(sl, worldPosition); Vec3 local = sub == null ? aim : Ships.dirToLocal(sub.logicalPose(), aim);
        yaw = (float) Math.toDegrees(Math.atan2(-local.x, local.z)); this.pitch = (float) -Math.toDegrees(Math.asin(net.minecraft.util.Mth.clamp(local.y, -1, 1)));
        fire(sl, gunner, aim); return true;
    }
    /** Direction that drops a round on the target, gravity counted. */
    public Vec3 lead(ServerLevel sl, Vec3 target) {
        WeaponKind k = kind(); Vec3 d = target.subtract(Ships.worldCenter(sl, worldPosition).add(0, 0.55, 0)); double flat = d.horizontalDistance(), up = 0;
        for (int i = 0; i < 3; i++) { double t = Math.sqrt(flat * flat + (d.y + up) * (d.y + up)) / k.speed; up = k.gravity * t * t / 2; }
        return new Vec3(d.x, d.y + up, d.z).normalize();
    }

    @Override public void sync() { sentYaw = yaw; sentPitch = pitch; sinceSync = 0; super.sync(); }

    public void tick() {
        if (level instanceof ServerLevel sl) serverTick(sl);
    }

    private void serverTick(ServerLevel sl) {
        ServerPlayer op = ShipControl.operator(sl, worldPosition);
        if (op == null) return;
        ShipControl.Station st = ShipControl.station(op);
        SubLevel sub = Ships.containing(sl, worldPosition);
        WeaponKind k = kind();
        Vec3 aim = Vec3.directionFromRotation(net.minecraft.util.Mth.clamp(st.pitch, -k.up, -k.down), st.yaw);
        Vec3 local = sub == null ? aim : Ships.dirToLocal(sub.logicalPose(), aim);
        float ny = (float) Math.toDegrees(Math.atan2(-local.x, local.z)), np = (float) -Math.toDegrees(Math.asin(net.minecraft.util.Mth.clamp(local.y, -1, 1)));
        yaw = ny; pitch = np;
        boolean moved = Math.abs(net.minecraft.util.Mth.wrapDegrees(ny - sentYaw)) > 0.5 || Math.abs(np - sentPitch) > 0.5;

        if (loaded.isEmpty()) {
            int slot = findAmmo(op, k);
            if (slot < 0) { if (st.fire) { st.fire = false; op.displayClientMessage(net.minecraft.network.chat.Component.translatable("endlessocean.weapon.no_ammo"), true); sl.playSound(null, op.blockPosition(), net.minecraft.sounds.SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7f, 1.3f); } reload = 0; }
            else if (++reload >= k.reload()) {
                // the round leaves the inventory only at the moment it is seated in the weapon
                loaded = op.getInventory().getItem(slot).split(1);
                reload = 0; sync();
                Vec3 w = Ships.worldCenter(sl, worldPosition);
                sl.playSound(null, w.x, w.y, w.z, Reg.SOUND_RELOAD.get(), SoundSource.BLOCKS, 0.8f, 1f);
            }
        } else if (st.fire) fire(sl, op, aim);
        st.fire = false;
        if (++sinceSync >= 3 && moved) sync();
    }

    private static int findAmmo(ServerPlayer p, WeaponKind k) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) if (inv.getItem(i).getItem() instanceof AmmoItem a && a.type.weapon == k) return i;
        return -1;
    }

    private void fire(ServerLevel sl, net.minecraft.world.entity.LivingEntity op, Vec3 aim) {
        if (!(loaded.getItem() instanceof AmmoItem ammo)) { loaded = ItemStack.EMPTY; return; }
        WeaponKind k = kind();
        loaded = ItemStack.EMPTY; firedAt = sl.getGameTime(); reload = 0;
        Vec3 base = Ships.worldCenter(sl, worldPosition).add(0, 0.55, 0), muzzle = base.add(aim.scale(1.3));
        SubLevel sub = Ships.containing(sl, worldPosition);
        Vec3 carry = sub == null ? Vec3.ZERO : Sable.HELPER.getVelocity(sl, sub, Vec3.atCenterOf(worldPosition)).scale(1 / 20.0);
        int n = ammo.type == AmmoType.SCATTER_SHOT ? 9 : 1;
        for (int i = 0; i < n; i++) {
            Vec3 d = n == 1 ? aim : aim.add(sl.random.nextGaussian() * 0.07, sl.random.nextGaussian() * 0.05, sl.random.nextGaussian() * 0.07).normalize();
            ShipProjectile s = new ShipProjectile(Reg.PROJECTILE.get(), sl);
            s.launch(op, ammo.type, muzzle, d.scale(k.speed).add(carry), worldPosition);
            sl.addFreshEntity(s);
        }
        Vessel ship = Fleet.of(sub); if (ship != null) ShipPhysics.impulse(ship, base, aim.scale(-k.recoil * EOConfig.RECOIL.get()));
        if (k == WeaponKind.CANNON) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 24, 0.3, 0.3, 0.3, 0.05);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.4, 0.2, 0.4, 0.02);
            sl.sendParticles(ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        }
        sl.playSound(null, muzzle.x, muzzle.y, muzzle.z, (k == WeaponKind.CANNON ? Reg.SOUND_CANNON : k == WeaponKind.HARPOON ? Reg.SOUND_HARPOON : Reg.SOUND_BALLISTA).get(), SoundSource.BLOCKS, k == WeaponKind.CANNON ? 4f : 1.6f, 0.95f + sl.random.nextFloat() * 0.1f);
        if (op instanceof ServerPlayer sp) com.raftime.endlessocean.boss.Encounter.noteWeaponUse(sp);
        sync();
    }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        if (!loaded.isEmpty()) t.put("Loaded", loaded.save(p));
        t.putInt("Reload", reload); t.putFloat("Yaw", yaw); t.putFloat("Pitch", pitch); t.putLong("Fired", firedAt);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        loaded = t.contains("Loaded") ? ItemStack.parseOptional(p, t.getCompound("Loaded")) : ItemStack.EMPTY;
        reload = t.getInt("Reload"); yaw = t.getFloat("Yaw"); pitch = t.getFloat("Pitch"); firedAt = t.getLong("Fired");
    }
}
