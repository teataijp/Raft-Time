package com.raftime.endlessocean.world;

import com.raftime.endlessocean.world.OceanLayout.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.*;

import java.util.Locale;
import java.util.function.*;

/** Hull shapes shared by sunken wrecks and drifting derelicts. */
public final class WreckBuilder {
    private WreckBuilder() {}
    public interface Sink { void set(int x, int y, int z, Block b); void chest(int x, int y, int z, Block b, boolean main); }
    public static int length(Hull h) { return switch (h) { case FISHING -> 4; case SAILBOAT -> 6; case MERCHANT -> 10; case WARSHIP -> 14; }; }

    /**
     * Draws a hull along z with the bow at +z. ruin is the share of planks missing.
     * Large hulls are decked over, and sealed leaves the hold free of holes so it can keep its air.
     */
    public static void hull(Sink s, Hull h, RandomSource r, float ruin, boolean sealed) {
        int len = length(h), half = switch (h) { case FISHING -> 1; case SAILBOAT -> 2; case MERCHANT -> 3; case WARSHIP -> 4; }, deep = switch (h) { case FISHING -> 1; case SAILBOAT -> 2; case MERCHANT -> 4; case WARSHIP -> 5; };
        Block plank = switch (h) { case FISHING -> Blocks.SPRUCE_PLANKS; case SAILBOAT -> Blocks.OAK_PLANKS; case MERCHANT -> Blocks.DARK_OAK_PLANKS; case WARSHIP -> Blocks.STRIPPED_DARK_OAK_WOOD; };
        Block log = h == Hull.SAILBOAT ? Blocks.OAK_LOG : h == Hull.FISHING ? Blocks.SPRUCE_LOG : Blocks.DARK_OAK_LOG;
        Predicate<Boolean> keep = tight -> tight && sealed || r.nextFloat() >= ruin;
        for (int z = -len; z <= len; z++) {
            double taper = z > 0 ? 1 - Math.pow(z / (double) (len + 1), 2.6) : 1 - 0.25 * Math.pow(-z / (double) (len + 1), 3);
            for (int y = 0; y <= deep; y++) {
                int w = (int) Math.round(half * taper * (0.62 + 0.38 * Math.min(1, (y + 0.6) / deep)));
                for (int x = -w; x <= w; x++) {
                    boolean shell = y == 0 || Math.abs(x) == w || Math.abs(z) == len;
                    boolean deck = deep >= 4 && y == deep - 1 && !(Math.abs(x) <= 1 && z >= -1 && z <= 1 && !sealed);
                    if (shell || deck) { if (keep.test(true)) s.set(x, y, z, y == 0 && x == 0 ? log : plank); }
                    else if (sealed && y < deep - 1) s.set(x, y, z, Blocks.AIR);
                }
            }
        }
        int deckY = deep >= 4 ? deep : 1;
        if (h != Hull.FISHING) for (int m = 0; m < (h == Hull.SAILBOAT ? 1 : h == Hull.MERCHANT ? 2 : 3); m++) {
            int mz = h == Hull.SAILBOAT ? 1 : h == Hull.MERCHANT ? -4 + m * 8 : -9 + m * 8, tall = 5 + half * 2 - (ruin > 0.1f ? r.nextInt(4) : 0);
            for (int y = 1; y <= tall; y++) s.set(0, deckY - 1 + y, mz, log);
            for (int x = -half; x <= half; x++) if (x != 0) { s.set(x, deckY + tall - 2, mz, Blocks.SPRUCE_FENCE); for (int y = 0; y < 3; y++) if (r.nextFloat() > ruin * 2.5f) s.set(x, deckY + tall - 3 - y, mz, h == Hull.WARSHIP ? Blocks.BLACK_WOOL : Blocks.WHITE_WOOL); }
        }
        if (h == Hull.WARSHIP) for (int z = -8; z <= 8; z += 4) { s.set(-half + 1, deckY, z, Blocks.IRON_BARS); s.set(half - 1, deckY, z, Blocks.IRON_BARS); }
        // supplies: the main chest carries the structure's single frame roll
        int hold = 1;
        s.chest(0, hold, -len + 2, Blocks.CHEST, true);
        if (h != Hull.FISHING) s.chest(half > 2 ? 1 : 0, hold, -len + 4, Blocks.BARREL, false);
        if (h == Hull.MERCHANT || h == Hull.WARSHIP) { s.chest(-1, hold, 2, Blocks.BARREL, false); s.chest(1, hold, 4, Blocks.CHEST, false); s.chest(-1, hold, -3, Blocks.BARREL, false); }
        if (h == Hull.WARSHIP) s.chest(1, hold, -6, Blocks.CHEST, false);
        s.set(half > 2 ? -1 : 0, hold, len > 6 ? 6 : 0, h == Hull.FISHING ? Blocks.COMPOSTER : Blocks.CRAFTING_TABLE);
        if (sealed) { s.set(0, hold, 0, Blocks.SEA_LANTERN); }
    }

    static void build(Painter p, OceanLayout l, Wreck w) {
        int floor = (int) Math.floor(l.seabed(w.x(), w.z()));
        paint(p.at(w.x(), floor, w.z(), w.turn()), w.hull(), RandomSource.create(w.seed()), w.deep());
    }

    private static void paint(Painter p, Hull h, RandomSource r, boolean deep) {
        hull(new Sink() {
            @Override public void set(int x, int y, int z, Block b) { p.set(x, y, z, b); }
            @Override public void chest(int x, int y, int z, Block b, boolean main) { p.chest(x, y, z, b, main ? "chests/wreck_main" : h == Hull.WARSHIP ? "chests/wreck_war" : "chests/wreck"); }
        }, h, r, deep ? 0.05f : 0.16f, deep && length(h) >= 10);
    }

    public static String placeNow(ServerLevel l, BlockPos at) {
        Hull h = Hull.values()[l.random.nextInt(4)];
        int y = 62; while (y > -50 && !l.getBlockState(at.atY(y)).isSolid()) y--;
        paint(new Painter(l, null).at(at.getX(), y, at.getZ(), l.random.nextInt(4)), h, l.random, false);
        return h == Hull.FISHING ? "fishing boat" : h == Hull.MERCHANT ? "merchant ship" : h.name().toLowerCase(Locale.ROOT);
    }
}
