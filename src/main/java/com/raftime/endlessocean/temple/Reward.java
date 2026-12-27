package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * What a won trial pays. Before the win there is nothing: no chest, no hidden store. After it there is one chest with one identity.
 *
 * With Lootr the chest is set as Lootr's own block from the start and given an id made from the place itself. Lootr files everybody's personal loot under that id, so
 * a chest that has to be set again (a crash between win and placing, a broken or carried off chest) shows each player what they left in it and never rolls anew.
 * Without Lootr a plain chest is shared by all, and one that is gone stays gone: setting it again would pay twice.
 */
final class Reward {
    /** stage: nothing earned, earned but not standing yet, standing (or was), and spent long ago by an earlier version. */
    private static final int NONE = 0, OWED = 1, GIVEN = 2, SPENT = 3; private static final String LOOTR_ID = "LootrId", MARK = "eo_reward"; private static final ResourceLocation LOOTR = ResourceLocation.fromNamespaceAndPath("lootr", "lootr_chest");
    private final Trial t; private final CompoundTag s; private final ResourceKey<LootTable> table; @Nullable private final BlockPos first; private final boolean drawn, aged; private boolean known, warned; @Nullable private BlockEntity standing;

    Reward(Trial t, boolean aged) {
        this.t = t; this.aged = aged; if (!t.s.contains("reward")) t.s.put("reward", new CompoundTag()); s = t.s.getCompound("reward"); table = IslePlacer.loot("temple:" + t.site.key()); BlockPos f = null; boolean d = false;
        for (Isle.Place p : t.site.places()) if (p.kind().equals(Anchor.HOOK) && p.arg().equals("reward")) f = p.pos(); else if (f == null && p.kind().equals(Anchor.CHEST) && p.arg().startsWith("temple:")) { f = p.pos(); d = true; } first = f; drawn = d;
    }
    private int stage() { return s.getInt("stage"); }
    private void stage(int n) { s.putInt("stage", n); t.save(); }
    /** The same for this place in every version, restart and repair. */
    UUID id() { return s.hasUUID("id") ? s.getUUID("id") : UUID.nameUUIDFromBytes(("endlessocean reward " + t.l.dimension().location() + " " + t.site.id()).getBytes(StandardCharsets.UTF_8)); }
    @Nullable BlockPos at() { return s.contains("at") ? BlockPos.of(s.getLong("at")) : first; }
    boolean owed() { return stage() == OWED; }
    static boolean chest(BlockState b) { return b.is(Blocks.CHEST) || BuiltInRegistries.BLOCK.getKey(b.getBlock()).equals(LOOTR); }
    static boolean lootr() { return ModList.get().isLoaded("lootr") && BuiltInRegistries.BLOCK.containsKey(LOOTR); }

    /** The win is written down first, on disk too; the chest follows and can be made good at any later time. */
    void earned() { if (stage() == NONE) stage(OWED); t.l.getDataStorage().save(); tick(List.of()); }

    /** Looks once at what stands there already: loot of earlier versions, or a chest whose win was lost in a crash. */
    void learn() {
        if (known || first == null || !t.l.isLoaded(at())) return; known = true; BlockEntity e = t.l.getBlockEntity(at());
        if (stage() == NONE && !t.won()) for (BlockPos p : seats()) if (t.l.isLoaded(p) && t.l.getBlockEntity(p) instanceof BlockEntity b && mine(b)) { Isles.LOG.info("[Temples] {} was won before the last crash; its chest is there", t.site); give(p, b); t.s.putBoolean("won", true); t.save(); t.open(); return; }
        if (stage() != NONE || !t.won() && !drawn) return;
        // versions before 2.1: the chest was set without a record of it, or even drawn with the island
        if (e instanceof RandomizableContainer || e != null && lootrId(e) != null) { UUID u = lootrId(e); if (u != null) s.putUUID("id", u); give(at(), e); }
        else if (t.won() || aged && !t.l.getBlockState(at()).is(Blocks.LIGHT)) stage(SPENT);
    }
    private void give(BlockPos p, BlockEntity e) { s.putLong("at", p.asLong()); standing = e; stage(GIVEN); }

    void tick(List<ServerPlayer> near) {
        if (first == null) return; learn(); if (!t.won() || stage() == NONE || stage() == SPENT) return; BlockPos p = at(); if (!t.l.isLoaded(p)) return;
        if (stage() == GIVEN) {
            if (standing != null && !standing.isRemoved() && t.l.getBlockEntity(p) == standing) return; BlockEntity e = t.l.getBlockEntity(p); if (e != null && (mine(e) || !lootr() && e instanceof RandomizableContainer)) { standing = e; return; }
            if (!lootr()) return; long now = t.l.getGameTime(); if (!s.contains("gone")) { s.putLong("gone", now); t.save(); } if (now - s.getLong("gone") < 100) return; // a chest that was broken comes back, for the sake of those who have not opened it yet
        }
        for (BlockPos q : seats()) if (free(q)) { if (set(q)) return; break; }
        // somebody built over every place it could take: nothing of theirs is touched, the chest waits
        for (int i = 0; i < 6; i++) t.glow(p, ParticleTypes.END_ROD, 2, .8); for (ServerPlayer q : near) if (Trial.close(q, p, 12)) q.displayClientMessage(Trial.text("reward.covered", p.getX(), p.getY(), p.getZ()), true);
    }

    /** Where the chest may stand: its own place, the spare one, then the floor around them. */
    private List<BlockPos> seats() {
        List<BlockPos> o = new ArrayList<>(); if (s.contains("at")) o.add(at()); o.add(first); Isle.Place two = t.hook("reward2"); if (two != null) o.add(two.pos());
        for (int r = 1; r <= 3; r++) for (int y : new int[]{0, 1, -1}) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.max(Math.abs(x), Math.abs(z)) == r) o.add(first.offset(x, y, z)); return o;
    }
    private boolean free(BlockPos p) {
        if (!t.l.isLoaded(p)) return false; BlockState b = t.l.getBlockState(p); return b.canBeReplaced() && !b.getFluidState().is(FluidTags.LAVA) && t.l.getBlockEntity(p) == null && t.l.getBlockState(p.below()).isFaceSturdy(t.l, p.below(), Direction.UP) && !t.l.getBlockState(p.above()).isRedstoneConductor(t.l, p.above());
    }
    private boolean set(BlockPos p) {
        boolean wet = t.l.getFluidState(p).is(FluidTags.WATER), lootr = lootr(); Direction f = Direction.NORTH; for (Direction d : Direction.Plane.HORIZONTAL) if (t.l.getBlockState(p.relative(d)).getCollisionShape(t.l, p.relative(d)).isEmpty()) { f = d; break; }
        BlockState b = (lootr ? BuiltInRegistries.BLOCK.get(LOOTR) : Blocks.CHEST).defaultBlockState(); if (b.hasProperty(ChestBlock.FACING)) b = b.setValue(ChestBlock.FACING, f); if (b.hasProperty(BlockStateProperties.WATERLOGGED)) b = b.setValue(BlockStateProperties.WATERLOGGED, wet);
        t.l.setBlock(p, b, 3); BlockEntity e = t.l.getBlockEntity(p); if (e == null) { warn("no chest could be set at " + p.toShortString()); return false; }
        CompoundTag n = e.saveWithoutMetadata(t.l.registryAccess()); n.putString("LootTable", table.location().toString()); n.remove("LootTableSeed"); if (lootr) n.putUUID(LOOTR_ID, id()); e.loadWithComponents(n, t.l.registryAccess()); e.getPersistentData().putUUID(MARK, id()); e.setChanged(); t.l.sendBlockUpdated(p, b, b, 3);
        if (lootr && !id().equals(lootrId(e))) { warn("this build of Lootr does not keep the id of a chest set by us; the reward waits. Please report your Lootr version"); t.l.removeBlock(p, false); return false; }
        s.remove("gone"); give(p.immutable(), e); t.glow(p, ParticleTypes.END_ROD, 60, 1.2); return true;
    }
    /** For /temple reset: takes the chest away. What players left in it stays filed under the same id. */
    void clear() { BlockPos p = at(); if (p != null && t.l.isLoaded(p) && t.l.getBlockEntity(p) instanceof BlockEntity e && mine(e)) t.l.removeBlock(p, false); }
    private void warn(String w) { if (!warned) Isles.LOG.error("[Temples] {}: {}", t.site, w); warned = true; }
    @Nullable private UUID lootrId(BlockEntity e) { if (!BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("lootr")) return null; CompoundTag n = e.saveWithoutMetadata(t.l.registryAccess()); return n.hasUUID(LOOTR_ID) ? n.getUUID(LOOTR_ID) : null; }
    private boolean mine(BlockEntity e) { CompoundTag n = e.getPersistentData(); return n.hasUUID(MARK) && n.getUUID(MARK).equals(id()) || id().equals(lootrId(e)); }
    String state() { return new String[]{"no reward yet", "reward owed", "reward at " + (at() == null ? "?" : at().toShortString()), "reward taken long ago"}[stage()]; }
}
