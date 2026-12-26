package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.isles.build.Scale;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.*;

/**
 * The great balance. Three levers lay salt of one, two and four units into one pan, sacks lie in the other; both pans have to hang level for a moment, for two loads one after the other.
 * Which weights are laid on is what counts and what is saved. Beam and pans are blocks moved in empty air only: whatever somebody built in their way stays, and the balance works on.
 */
final class Weigh extends Trial {
    private static final Map<String, BlockState> STATES = new HashMap<>(); private static final int STILL = 30;
    private final BlockPos hub = at("scale"); private final int turn = (int) r("scale"); private final List<BlockPos> levers = all("lever"), lamps = all("round"); private final int[] load; private int tilt, mask, cargo, still; private Map<BlockPos, BlockState> shown;

    Weigh(ServerLevel l, Site i, CompoundTag s, Runnable d) {
        super(l, i, s, d); load = new int[lamps.size()]; for (int k = 0; k < load.length; k++) load[k] = (int) r("round" + k); int[] was = s.getIntArray("shown"); if (was.length == 3) { tilt = was[0]; mask = was[1]; cargo = was[2]; } else { cargo = load[0]; tilt = Scale.tilt(0, cargo); }
        for (int k = 0; k < levers.size(); k++) { int n = k; lever("lever" + k, levers.get(k), () -> (laid() >> n & 1) == 1); } lever("clear", at("clear"), () -> false);
    }
    private void lever(String key, BlockPos p, java.util.function.BooleanSupplier on) { BlockState now = l.getBlockState(p), base = now.is(Blocks.LEVER) ? now : Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR); station(key, p, () -> base.setValue(LeverBlock.POWERED, on.getAsBoolean())); }
    @Override String name() { return "weigh"; }
    private int laid() { return s.getInt("laid"); }
    private int round() { return Math.min(Integer.bitCount(lit()), load.length); }
    /** The load on the scale: after the win the last one stays, and the pans hang level. */
    private int sacks() { return load[Math.min(round(), load.length - 1)]; }

    @Override void restore() { for (Station q : List.copyOf(parts())) q.show(); for (int k = 0; k < lamps.size(); k++) bulb(lamps.get(k), lit(k)); shown = blocks(tilt, mask, cargo); hang(shown, shown); }
    @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
        int i = levers.indexOf(b); boolean clear = b.equals(at("clear")); if (i < 0 && !clear) return false; if (won()) return true; s.putInt("laid", clear ? 0 : laid() ^ 1 << i); still = 0; save(); for (Station q : parts()) q.show();
        l.playSound(null, b, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .7f, clear ? .6f : .9f); l.playSound(null, hub.above(6), SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 1.4f, .7f); tell(p, "laid", Scale.sum(laid())); return true;
    }
    @Override void run(List<ServerPlayer> near, long t) {
        if (t % 5 != 0) return; int want = Scale.tilt(laid(), sacks());
        if (mask != laid() || cargo != sacks() || tilt != want) {
            boolean lift = tilt != want; if (lift) tilt += Integer.signum(want - tilt); mask = laid(); cargo = sacks(); s.putIntArray("shown", new int[]{tilt, mask, cargo}); save(); Map<BlockPos, BlockState> next = blocks(tilt, mask, cargo); hang(shown, next); shown = next; still = 0;
            if (lift) { for (ServerPlayer p : near) if (shown.containsKey(p.blockPosition())) p.teleportTo(p.getX(), p.blockPosition().getY() + 1.05, p.getZ()); l.playSound(null, hub.above(Scale.AXLE), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2, .6f); }
            return;
        }
        if (won() || Scale.sum(laid()) != sacks()) { still = 0; return; } if (t % 10 == 0) for (int e = -1; e <= 1; e += 2) glow(world(e * Scale.ARM, Scale.PAN + 1, 2), ParticleTypes.WAX_OFF, 4, .8); if ((still += 5) < STILL) return;
        int k = round(); light(k, lamps.get(k)); still = 0; bolt(k + 1); l.playSound(null, at("safe.a"), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2, .6f); if (round() == load.length) { win(); return; }
        s.putInt("laid", 0); save(); for (Station q : parts()) q.show(); for (ServerPlayer p : near) tell(p, "next");
    }
    /** The bolt slides half way after the first load, all of it after the last. Only its own copper is touched. */
    private void bolt(int part) { List<BlockPos> o = new ArrayList<>(); for (BlockPos q : span("bolt")) o.add(q.immutable()); o.sort(Comparator.comparingInt(q -> q.distManhattan(at("bolt.a")))); for (int i = 0; i < o.size() * part / load.length; i++) take(o.get(i), Blocks.WAXED_WEATHERED_COPPER); }
    private void take(BlockPos q, Block b) { if (l.isLoaded(q) && l.getBlockState(q).is(b)) set(q, AIR); }
    @Override void open() { bolt(load.length); for (BlockPos q : span("safe")) take(q, Blocks.WAXED_WEATHERED_CUT_COPPER); glow(at("safe.a"), ParticleTypes.WAX_ON, 40, 1.5); }
    @Override public String state() { return "load " + Math.min(round() + 1, load.length) + " of " + load.length + ": " + sacks() + " sacks against " + Scale.sum(laid()) + (tilt == 0 ? ", level" : ", tilted " + tilt); }

    // ------------------------------------------------------------ the moving parts
    private BlockPos world(int u, int y, int v) { int c = new int[]{1, 0, -1, 0}[turn & 3], n = new int[]{0, 1, 0, -1}[turn & 3]; return hub.offset(u * c - v * n, y, u * n + v * c); }
    private Map<BlockPos, BlockState> blocks(int tilt, int mask, int cargo) { Map<BlockPos, BlockState> o = new LinkedHashMap<>(); for (Scale.Cell q : Scale.cells(tilt, mask, cargo)) o.put(world(q.u(), q.y(), q.v()), state(q.state())); return o; }
    private static BlockState state(String t) { return STATES.computeIfAbsent(t, k -> { try { return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), k, false).blockState(); } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { throw new IllegalStateException(k, e); } }); }
    private void hang(Map<BlockPos, BlockState> old, Map<BlockPos, BlockState> now) { old.forEach((p, b) -> { if (!now.containsKey(p) && l.isLoaded(p) && l.getBlockState(p).is(b.getBlock())) set(p, AIR); }); now.forEach((p, b) -> { if (!l.isLoaded(p)) return; BlockState q = l.getBlockState(p); BlockState was = old.get(p); if (q != b && (q.isAir() || q.canBeReplaced() && q.getFluidState().isEmpty() || was != null && q.is(was.getBlock()))) set(p, b); }); }
    /** Copper, salt and sacks come back with the next move, so they drop nothing. */
    @Override boolean prop(BlockPos p, BlockState b) { BlockState q = shown == null ? null : shown.get(p); return q != null && q.is(b.getBlock()); }
}
