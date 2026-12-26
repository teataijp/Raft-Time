package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.MirrorBlock;
import com.raftime.endlessocean.isles.build.Light;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/**
 * Three mirrors carry a beam into the stone eye. The beam is worked out here on the server from the poses on record and whatever stands in its way in the world;
 * display entities make it visible, by day, by night and with any or no shader. Any path counts that goes over all three mirrors.
 */
final class Prism extends Trial {
    private static final String BEAM = "eo_beam"; private final BlockPos source = at("source"), eye = at("eye"); private final int heading = (int) r("source"), y = source.getY(); private final List<BlockPos> mirrors = all("mirror"), lamps = all("receiver");
    private final int[] start, pose; private Light.Ray ray; private String drawn = ""; private final List<Entity> shown = new ArrayList<>(); private int held;

    Prism(ServerLevel l, Site i, CompoundTag s, Runnable d) {
        super(l, i, s, d); start = new int[mirrors.size()]; for (int k = 0; k < start.length; k++) start[k] = (int) r("mirror" + k); int[] kept = s.getIntArray("poses"); pose = kept.length == start.length ? kept.clone() : start.clone();
        for (int k = 0; k < pose.length; k++) { int n = k; pose[k] &= 7; station("mirror" + k, mirrors.get(k), () -> Reg.MIRROR.get().defaultBlockState().setValue(MirrorBlock.POSE, pose[n])); } BlockState lever = l.getBlockState(at("reset")).is(Blocks.LEVER) ? l.getBlockState(at("reset")) : Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR); station("reset", at("reset"), () -> lever);
    }
    @Override String name() { return "prism"; }
    @Override void restore() { for (Station q : List.copyOf(parts())) q.show(); clear(true); }
    @Override void sleep() { clear(true); }

    @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
        if (b.equals(at("reset"))) { if (won()) return true; System.arraycopy(start, 0, pose, 0, pose.length); keep(); l.playSound(null, b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1, .7f); tell(p, "reset"); return true; }
        int i = mirrors.indexOf(b); if (i < 0) return false; if (won()) return true; pose[i] = Math.floorMod(pose[i] + (p.isShiftKeyDown() && l.getBlockState(b).is(Reg.MIRROR.get()) ? -1 : 1), 8); keep(); l.playSound(null, b, SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 1.4f + .06f * pose[i]); return true;
    }
    private void keep() { s.putIntArray("poses", pose.clone()); save(); held = 0; for (Station q : parts()) q.show(); trace(); }

    private void trace() {
        int[][] m = new int[pose.length][]; for (int k = 0; k < m.length; k++) m[k] = new int[]{mirrors.get(k).getX(), mirrors.get(k).getZ(), pose[k]}; BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        ray = Light.run(source.getX(), source.getZ(), heading, m, new int[]{eye.getX(), eye.getZ()}, (x, z) -> { q.set(x, y, z); return !l.isLoaded(q) || !l.getBlockState(q).isSolidRender(l, q); }, 96);
        for (int k = 0; k < lamps.size(); k++) bulb(lamps.get(k), ray.hit().contains(k)); StringBuilder w = new StringBuilder().append(won()); for (int[] c : ray.corners()) w.append(' ').append(c[0]).append(',').append(c[1]); if (!w.toString().equals(drawn)) { drawn = w.toString(); clear(false); draw(); }
    }
    @Override void run(List<ServerPlayer> near, long t) {
        if (t % 10 != 0 && ray != null) return; trace(); if (t % 200 == 0) strays();
        if (ray.end() == 0) { int[] c = ray.last(); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, c[0] + .5, y + .5, c[1] + .5, 5, .2, .2, .2, .05); }
        if (won()) return; if (!ray.reaches(pose.length)) { held = 0; return; } if (++held == 1) { l.playSound(null, eye, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2, 1.3f); glow(eye, ParticleTypes.END_ROD, 20, .6); } else if (held > 2) win(); // it has to stand for a second
    }
    /** The iris folds away; only its own leaves are touched. */
    @Override void open() { for (BlockPos q : span("iris")) if (l.isLoaded(q) && l.getBlockState(q).is(Blocks.WAXED_EXPOSED_CUT_COPPER)) set(q, AIR); glow(eye, ParticleTypes.END_ROD, 60, 2); }
    @Override public String state() { return "poses " + Arrays.toString(pose) + (ray == null ? "" : ", light over " + ray.hit() + (ray.end() == 1 ? " into the eye" : " and no further")); }

    // ------------------------------------------------------------ the beam
    private void clear(boolean strays) { for (Entity e : shown) e.discard(); shown.clear(); if (strays) { strays(); drawn = ""; } }
    /** Beams an earlier run left behind, in a crash or in a chunk that came up late. */
    private void strays() { for (Entity e : l.getEntitiesOfClass(Display.BlockDisplay.class, box(), e -> e.getTags().contains(BEAM) && !shown.contains(e))) e.discard(); }
    private void draw() { List<int[]> c = ray.corners(); for (int i = 0; i + 1 < c.size(); i++) { rod(c.get(i), c.get(i + 1), .13, "minecraft:white_concrete"); rod(c.get(i), c.get(i + 1), .36, won() ? "minecraft:yellow_stained_glass" : "minecraft:white_stained_glass"); } }
    private void rod(int[] a, int[] b, double w, String block) {
        double dx = b[0] - a[0], dz = b[1] - a[1], n = Math.hypot(dx, dz), h = Math.atan2(dx, dz); if (n < .5) return; CompoundTag t = new CompoundTag(), m = new CompoundTag(), bs = new CompoundTag(), light = new CompoundTag();
        m.put("translation", floats(-w / 2 * Math.cos(h), -w / 2, w / 2 * Math.sin(h))); m.put("left_rotation", floats(0, Math.sin(h / 2), 0, Math.cos(h / 2))); m.put("scale", floats(w, w, n)); m.put("right_rotation", floats(0, 0, 0, 1)); bs.putString("Name", block); light.putInt("sky", 15); light.putInt("block", 15);
        t.put("transformation", m); t.put("block_state", bs); t.put("brightness", light); t.putFloat("view_range", 2); Display.BlockDisplay e = EntityType.BLOCK_DISPLAY.create(l); if (e == null) return; e.load(t); e.moveTo(a[0] + .5, y + .5, a[1] + .5, 0, 0); e.addTag(BEAM); if (l.addFreshEntity(e)) shown.add(e);
    }
    private static ListTag floats(double... v) { ListTag o = new ListTag(); for (double d : v) o.add(FloatTag.valueOf((float) d)); return o; }
}
