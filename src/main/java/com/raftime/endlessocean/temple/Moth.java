package com.raftime.endlessocean.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.*;

/**
 * The four eyes on the wings light up in the order of the archive; the four stone scales in the gallery have to be touched in the same order. The cord shows it again as often as anybody likes.
 * A slip clears the attempt and nothing else. One hand or several, it is the order that counts.
 */
final class Moth extends Trial {
    private static final int BEAT = 24, GLOW = 16; private static final float[] PITCH = {.7f, .94f, 1.26f, 1.68f};
    private final List<BlockPos> scales = all("scale"), lamps = all("lamp"); private final List<List<BlockPos>> eyes = new ArrayList<>(); private final int[] order = new int[4], off = new int[4]; private int show = -1, pause; private boolean greeted;

    Moth(ServerLevel l, Site i, CompoundTag s, Runnable d) {
        super(l, i, s, d); for (int k = 0; k < 4; k++) { order[k] = (int) r("order" + k); eyes.add(all("eye" + k)); keep("scale" + k, scales.get(k), Blocks.WAXED_COPPER_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true)); }
        keep("cord", at("cord"), Blocks.BELL.defaultBlockState().setValue(BlockStateProperties.BELL_ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
    }
    private void keep(String key, BlockPos p, BlockState usual) { BlockState now = l.getBlockState(p), look = now.is(usual.getBlock()) ? now : usual; station(key, p, () -> look); }
    @Override String name() { return "moth"; }
    private int done() { return s.getInt("done"); }
    private void done(int n) { s.putInt("done", n); save(); }
    private void light(int i, boolean on) { bulb(lamps.get(i), on); for (BlockPos q : eyes.get(i)) bulb(q, on); }
    private void flash(int i, int ticks) { light(i, true); off[i] = ticks; l.playSound(null, lamps.get(i), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 2, PITCH[i]); BlockPos e = eyes.get(i).get(0); l.playSound(null, e, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 3, PITCH[i]); glow(lamps.get(i).above(), ParticleTypes.END_ROD, 6, .3); }
    @Override void restore() { for (Station q : List.copyOf(parts())) q.show(); for (int i = 0; i < 4; i++) light(i, won()); if (won()) for (BlockPos q : span("panel")) leaf(q); }
    @Override void sleep() { show = -1; greeted = false; }

    @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
        if (b.equals(at("cord"))) { l.playSound(null, b, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1, 1.2f); if (!won() && show < 0) begin(); return true; }
        int i = scales.indexOf(b); if (i < 0) i = lamps.indexOf(b); if (i < 0) return false; if (won()) return true; if (show >= 0) { tell(p, "watch"); return true; } if (pause > 0) return true; pause = 5; flash(i, 10);
        if (order[done()] == i) { done(done() + 1); tell(p, "right", done()); if (done() == 4) win(); }
        else { done(0); l.playSound(null, b, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.5f, .6f); glow(b, ParticleTypes.SMOKE, 12, .3); tell(p, "wrong"); } return true;
    }
    private void begin() { done(0); for (int i = 0; i < 4; i++) { off[i] = 0; light(i, false); } show = 0; }
    @Override void run(List<ServerPlayer> near, long t) {
        if (pause > 0) pause--; for (int i = 0; i < 4; i++) if (off[i] > 0 && --off[i] == 0 && !won()) light(i, false);
        if (won()) { if (t % 8 == 0) fold(); return; }
        if (show >= 0) { int k = show / BEAT; if (k >= 4) show = -1; else { if (show % BEAT == 0) flash(order[k], GLOW); show++; } return; }
        if (!greeted && t % 10 == 0 && done() == 0) for (ServerPlayer p : near) if (close(p, at("cord"), 14)) { greeted = true; tell(p, "watch"); begin(); break; }
    }
    /** The panels fold from the middle outwards, one pair after the other. */
    private void fold() {
        BlockPos a = at("panel.a"), b = at("panel.b"); int best = 99; List<BlockPos> next = new ArrayList<>(); for (BlockPos q : BlockPos.betweenClosed(a, b)) { if (!l.isLoaded(q) || !l.getBlockState(q).is(Blocks.WAXED_WEATHERED_CUT_COPPER)) continue; int d = Math.abs(2 * q.getX() - a.getX() - b.getX()) + Math.abs(2 * q.getZ() - a.getZ() - b.getZ()); if (d < best) { best = d; next.clear(); } if (d == best) next.add(q.immutable()); }
        if (next.isEmpty()) return; for (BlockPos q : next) leaf(q); l.playSound(null, next.get(0), SoundEvents.COPPER_DOOR_OPEN, SoundSource.BLOCKS, 2, .6f);
    }
    private void leaf(BlockPos q) { if (l.isLoaded(q) && l.getBlockState(q).is(Blocks.WAXED_WEATHERED_CUT_COPPER)) set(q, AIR); }
    @Override void open() { show = -1; for (int i = 0; i < 4; i++) { off[i] = 0; light(i, true); } fold(); glow(at("cord"), ParticleTypes.END_ROD, 40, 2); }
    @Override public String state() { return show >= 0 ? "showing the order" : done() + " of 4 right"; }
}
