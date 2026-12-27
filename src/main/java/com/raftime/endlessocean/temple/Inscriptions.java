package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.Isle;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.*;

/** The signs of one temple: written, standing, and free to be read from four blocks away (see Sight). */
public final class Inscriptions {
    private final ServerLevel l; private final CompoundTag s; private final Runnable dirty; private final List<Isle.Place> texts = new ArrayList<>();
    /** Played before there was this care: whoever built here since may have meant it. */
    private final boolean aged; private int cleared;

    /** s is the temple's saved page, before anything else is written to it. */
    Inscriptions(ServerLevel l, List<Isle.Place> places, CompoundTag s, Runnable dirty) {
        this.l = l; this.s = s; this.dirty = dirty; aged = !s.isEmpty() && !s.contains("read"); if (!aged && !s.contains("read")) s.putInt("read", 0); for (Isle.Place p : places) if (p.kind().equals(Anchor.HOOK) && p.arg().startsWith("sign:")) texts.add(p);
    }
    /** Blocks taken away or signs put back since the temple woke. */
    public int cleared() { return cleared; }
    public List<Isle.Place> all() { return texts; }
    /** Called when the temple wakes and every two seconds while somebody is there: at most a few dozen blocks are looked at. */
    void keep() { for (int i = 0; i < texts.size(); i++) keep(i); }
    /** A broken sign comes back, so it gives nothing. */
    boolean owns(BlockPos p, BlockState b) { if (b.getBlock() instanceof SignBlock) for (Isle.Place q : texts) if (q.pos().equals(p)) return true; return false; }

    /**
     * Keeps an inscription where it can be read. Everything the world generator does (trees, snow, other mods' buildings, water that settles) is over before anybody is near enough to wake the temple,
     * so the first look takes away whatever is not in the drawing. Later only what grows or falls is cleared: a player's wall before a sign is the player's.
     */
    private void keep(int n) {
        Isle.Place q = texts.get(n); BlockPos p = q.pos(); if (!l.isLoaded(p)) return; BlockState b = l.getBlockState(p); int code = (int) q.r(), way = Sight.way(code); boolean told = way >= 0, first = n < 31 && (s.getInt("read") >> n & 1) == 0;
        if (!told && b.getBlock() instanceof StandingSignBlock) { int turn = b.getValue(StandingSignBlock.ROTATION); for (int i = 0; i < 4; i++) if (Sight.turn(i) == turn) way = i; } if (way < 0) { write(q); return; } int dx = Sight.WAY[way][0], dz = Sight.WAY[way][1]; if (!l.isLoaded(p.offset(dx * 4, 0, dz * 4))) return;
        if (!(b.getBlock() instanceof SignBlock)) {
            if (!told || !(b.isAir() || b.liquid() || first && !l.getBlockState(p).hasBlockEntity() && !aged || natural(b, first))) return; boolean wet = b.getFluidState().is(FluidTags.WATER); BlockPos u = p.below(); if (!Sight.wall(code) && !l.getBlockState(u).isFaceSturdy(l, u, Direction.UP) && l.getBlockState(u).canBeReplaced()) l.setBlock(u, Blocks.DEEPSLATE.defaultBlockState(), Trial.QUIET);
            BlockState o = Sight.wall(code) ? Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.byName(Sight.name(way))) : Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, Sight.turn(way)); l.setBlock(p, o.setValue(SignBlock.WATERLOGGED, wet), Trial.QUIET); cleared++;
        }
        for (int[] e : Sight.SPACE) { BlockPos c = p.offset(dx * e[0], e[1], dz * e[0]); BlockState o = l.getBlockState(c); if (o.isAir() || o.getBlock() instanceof LiquidBlock || o.getBlock() instanceof BubbleColumnBlock || !(told && first && !aged && !o.hasBlockEntity() || natural(o, told && first))) continue; if (o.getBlock() instanceof DoublePlantBlock) { BlockPos h = o.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER ? c.above() : c.below(); if (l.getBlockState(h).is(o.getBlock())) l.setBlock(h, l.getFluidState(h).createLegacyBlock(), Trial.QUIET); } l.setBlock(c, o.getFluidState().createLegacyBlock(), Trial.QUIET); cleared++; }
        write(q); if (first && n < 31) { s.putInt("read", s.getInt("read") | 1 << n); dirty.run(); }
    }
    /** What grows, falls or freezes by itself; ground too for a sign nobody has looked after yet. */
    private static boolean natural(BlockState b, boolean ground) {
        Block k = b.getBlock(); if (b.hasBlockEntity()) return false; if (k instanceof BushBlock || k instanceof GrowingPlantBlock || k instanceof VineBlock || k instanceof MultifaceBlock || k instanceof CarpetBlock && b.is(Blocks.MOSS_CARPET) || k instanceof SnowLayerBlock || k instanceof BaseCoralPlantTypeBlock || k instanceof BambooStalkBlock || k instanceof SugarCaneBlock || k instanceof CactusBlock) return true;
        if (b.is(BlockTags.LEAVES) || b.is(BlockTags.SNOW) || b.is(BlockTags.ICE) || b.is(BlockTags.SAND) || b.is(Blocks.GRAVEL) || b.is(BlockTags.REPLACEABLE)) return true;
        return ground && (b.is(BlockTags.DIRT) || b.is(BlockTags.LOGS) || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(BlockTags.CORAL_BLOCKS));
    }
    /** What stands on an inscription's reading line or in its place, for tests; empty when it can be read. */
    public String unread(Isle.Place q) {
        StringBuilder o = new StringBuilder(); if (!(l.getBlockEntity(q.pos()) instanceof SignBlockEntity e) || !e.isWaxed()) return "no sign"; int w = Sight.way((int) q.r()); if (w < 0) return "no direction"; BlockState b = l.getBlockState(q.pos()); if (b.getBlock() instanceof StandingSignBlock ? b.getValue(StandingSignBlock.ROTATION) != Sight.turn(w) : b.getValue(WallSignBlock.FACING) != Direction.byName(Sight.name(w))) o.append("turned "); for (int[] c : Sight.SPACE) { BlockState k = l.getBlockState(q.pos().offset(Sight.WAY[w][0] * c[0], c[1], Sight.WAY[w][1] * c[0])); if (!k.isAir() && !(k.getBlock() instanceof LiquidBlock) && !(k.getBlock() instanceof BubbleColumnBlock)) o.append(c[0]).append('/').append(c[1]).append(' ').append(k.getBlock()).append(' '); } return o.toString();
    }
    /** Writes an inscription on both faces. True when done. */
    private boolean write(Isle.Place q) {
        if (!l.isLoaded(q.pos())) return false; BlockState b = l.getBlockState(q.pos()); if (!(b.getBlock() instanceof SignBlock)) return true; if (!(l.getBlockEntity(q.pos()) instanceof SignBlockEntity e)) return true; if (e.isWaxed()) return true;
        SignText t = e.getFrontText(); for (int i = 0; i < 4; i++) t = t.setMessage(i, Component.translatable("endlessocean.sign." + q.arg().substring(5) + "." + (i + 1))); t = t.setColor(DyeColor.CYAN).setHasGlowingText(true); e.setText(t, true); e.setText(t, false); e.setWaxed(true); e.setChanged(); l.sendBlockUpdated(q.pos(), b, b, 3); return true;
    }
}
