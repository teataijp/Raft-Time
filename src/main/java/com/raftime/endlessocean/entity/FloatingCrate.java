package com.raftime.endlessocean.entity;

import com.raftime.endlessocean.Reg;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;

/** A big crate of ship's stores adrift, two blocks each way. It opens like a chest, one inventory for everybody, and goes down once it has been emptied. */
public class FloatingCrate extends FloatingEntity {
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "floating/crate"));
    /** Ticks after which a crate nobody ever touched is forgotten, once nobody is near it. */
    private static final int KEEP = 72000;
    private static final EntityDataAccessor<Boolean> OPENED = SynchedEntityData.defineId(FloatingCrate.class, EntityDataSerializers.BOOLEAN), SINKING = SynchedEntityData.defineId(FloatingCrate.class, EntityDataSerializers.BOOLEAN);
    private int viewers, bare, sinking; private Player opener; private float wear; private long born = -1;
    /** Client: how near the gulls are, 1 over an untouched crate by day and 0 once they have gone. */
    public float gulls = 1;
    public final SimpleContainer items = new SimpleContainer(27) {
        // a crate at the foot of a high hull still has to be within reach of whoever hooked it from the deck
        @Override public boolean stillValid(Player p) { return !isRemoved() && !isSinking() && p.distanceToSqr(FloatingCrate.this) < 16 * 16; }
        @Override public void startOpen(Player p) { if (!p.isSpectator()) viewers++; }
        @Override public void stopOpen(Player p) { if (p.isSpectator()) return; viewers = Math.max(0, viewers - 1); if (viewers == 0 && !isRemoved()) playSound(SoundEvents.BARREL_CLOSE, 0.6f, 0.8f); }
    };

    public FloatingCrate(EntityType<?> t, Level l) { super(t, l); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(OPENED, false); b.define(SINKING, false); }
    @Override public double draft() { return 0.7; }
    public boolean isOpened() { return entityData.get(OPENED); }
    public boolean isSinking() { return entityData.get(SINKING); }
    /** Solid to swim against and to stand on, except where it is lashed to a ship and would shove people about on deck. */
    @Override public boolean canBeCollidedWith() { return !isRemoved() && !isCaught() && !isSinking(); }
    @Override public boolean isPickable() { return super.isPickable() && !isSinking(); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 176 * 176; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(6, 0, 6).expandTowards(0, 11, 0); }

    /** Fresh stores and one to three treasures, by the loot table. */
    public void fill(ServerLevel l) {
        born = l.getGameTime();
        l.getServer().reloadableRegistries().getLootTable(LOOT).fill(items, new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, position()).create(LootContextParamSets.CHEST), l.random.nextLong());
    }

    @Override
    public void tick() {
        if (!level().isClientSide && isSinking()) { goDown(); return; }
        super.tick(); if (level().isClientSide) { boolean day = level().getDayTime() % 24000 < 13000; gulls = net.minecraft.util.Mth.clamp(gulls + (isOpened() || isCaught() || !day ? -0.012f : 0.012f), 0, 1); return; }
        if (isOpened() && viewers == 0 && items.isEmpty()) { if (++bare > 40) { if (netPos != null) castOff(); entityData.set(SINKING, true); playSound(SoundEvents.GENERIC_SPLASH, 0.5f, 0.7f); } } else bare = 0;
        if (tickCount % 200 == 0 && !claimed && level().getGameTime() - born > KEEP && level().getNearestPlayer(this, 128) == null) discard();
    }

    private void goDown() {
        if (++sinking > 100) { discard(); return; }
        setPos(getX(), getY() - Math.min(0.09, sinking * 0.002), getZ());
        if (sinking % 5 == 0 && level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + getBbHeight(), getZ(), 6, 0.6, 0.1, 0.6, 0.05);
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (p.isSpectator() || isSinking()) return InteractionResult.PASS;
        if (!level().isClientSide) open(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    public void open(Player p) {
        if (isRemoved() || isSinking()) return;
        claimed = true; entityData.set(OPENED, true); opener = p;
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, items), getDisplayName())); playSound(SoundEvents.BARREL_OPEN, 0.7f, 0.8f);
    }
    /** While somebody has it open it keeps beside them, also when their ship sails on. */
    @Override protected Vec3 station() {
        if (viewers == 0 || opener == null || opener.isRemoved() || opener.containerMenu == opener.inventoryMenu) return null;
        var s = com.raftime.endlessocean.ship.Ships.under(opener); return s == null ? Vec3.ZERO : wayOf(s);
    }
    /** Hauled in with a hook, it opens at once: from a high deck nobody could reach down to it. */
    @Override protected void alongside(Player p) { open(p); }

    /** Only a player's own hands or tools break it. Shots, rams, storms and creatures do nothing to it. */
    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved() || isSinking() || !(src.getDirectEntity() instanceof Player p)) return false;
        playSound(SoundEvents.WOOD_HIT, 1, 0.7f); claimed = true; wear += amount;
        if (wear < 14 && !p.isCreative()) return true;
        Containers.dropContents(level(), this, items); items.clearContent(); if (!p.isCreative()) spawnAtLocation(new ItemStack(Items.SPRUCE_PLANKS, 4));
        playSound(SoundEvents.WOOD_BREAK, 1, 0.8f); discard();
        return true;
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY); for (int i = 0; i < 27; i++) l.set(i, items.getItem(i));
        ContainerHelper.saveAllItems(t, l, registryAccess()); t.putBoolean("Opened", isOpened()); t.putLong("Born", born);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY); ContainerHelper.loadAllItems(t, l, registryAccess()); for (int i = 0; i < 27; i++) items.setItem(i, l.get(i));
        entityData.set(OPENED, t.getBoolean("Opened")); born = t.contains("Born") ? t.getLong("Born") : level().getGameTime();
    }
}
