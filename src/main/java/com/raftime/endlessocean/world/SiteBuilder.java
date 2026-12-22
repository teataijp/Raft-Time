package com.raftime.endlessocean.world;

import com.raftime.endlessocean.world.OceanLayout.*;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.*;

/** Things people left behind on the islands. Each site has one main chest with the island's single frame roll. */
final class SiteBuilder {
    private SiteBuilder() {}
    private static final String MAIN = "chests/island_main", SIDE = "chests/island";

    static void build(Painter p, OceanLayout l, Island i) {
        RandomSource r = RandomSource.create(i.seed());
        switch (i.site()) {
            case VILLAGE -> village(p, l, i, r); case MINE -> mine(p, l, i, r); case OUTPOST -> outpost(p, l, i, r);
            case LIGHTHOUSE -> lighthouse(p, l, i, r); case TEMPLE -> temple(p, l, i, r); default -> {}
        }
    }
    private static int ground(OceanLayout l, int x, int z) { return Math.max(63, (int) Math.floor(l.height(x, z))); }
    /** Picks a spot at a share of the radius, avoiding the volcano's crater. */
    private static int[] spot(OceanLayout l, Island i, RandomSource r, double a, double k) { int x = i.x() + (int) (Math.cos(a) * i.radius() * k), z = i.z() + (int) (Math.sin(a) * i.radius() * k); return new int[]{x, ground(l, x, z), z}; }

    private static void village(Painter p, OceanLayout l, Island i, RandomSource r) {
        boolean dry = i.biome() == Biome.DESERT || i.biome() == Biome.VOLCANIC;
        Block wall = dry ? Blocks.CUT_SANDSTONE : i.biome() == Biome.FROZEN ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS, post = dry ? Blocks.SANDSTONE : i.biome() == Biome.FROZEN ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG, roof = dry ? Blocks.SANDSTONE_SLAB : Blocks.SPRUCE_SLAB;
        int n = 3 + r.nextInt(3); double a0 = r.nextDouble() * 6.28;
        for (int k = 0; k < n; k++) {
            int[] s = spot(l, i, r, a0 + k * 6.28 / n, 0.42); int turn = r.nextInt(4), type = r.nextInt(3); long hs = r.nextLong();
            p.at(s[0], s[1], s[2], turn);
            RandomSource h = RandomSource.create(hs);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                p.footing(x, 0, z, Blocks.COBBLESTONE); p.set(x, 0, z, wall);
                boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3, corner = Math.abs(x) == 3 && Math.abs(z) == 3;
                for (int y = 1; y <= 4; y++) {
                    if (corner) p.set(x, y, z, post);
                    else if (edge && y < 4) { boolean door = z == 3 && x == 0 && y < 3, win = y == 2 && (x == 0 || z == 0) && !door; float f = h.nextFloat(); p.set(x, y, z, door || f < 0.12f ? Blocks.AIR : win ? Blocks.GLASS_PANE : wall); }
                    else p.set(x, y, z, y == 4 ? h.nextFloat() < 0.15f ? Blocks.AIR : roof : Blocks.AIR);
                }
            }
            p.set(-2, 1, -2, type == 0 ? Blocks.FURNACE : type == 1 ? Blocks.CRAFTING_TABLE : Blocks.BREWING_STAND);
            p.set(2, 1, -2, Blocks.HAY_BLOCK); if (h.nextInt(3) == 0) p.set(2, 1, 0, Blocks.BOOKSHELF);
            p.chest(0, 1, -2, k == 0 ? Blocks.CHEST : Blocks.BARREL, k == 0 ? MAIN : SIDE);
            if (h.nextInt(2) == 0) p.mob(0, 1, 0, EntityType.ZOMBIE_VILLAGER);
        }
        int[] c = spot(l, i, r, 0, 0); p.at(c[0], c[1], c[2], 0);
        if (i.biome() != Biome.VOLCANIC) { p.box(-1, 0, -1, 1, 1, 1, Blocks.COBBLESTONE); p.set(0, 1, 0, Blocks.WATER); p.set(-1, 2, -1, Blocks.OAK_FENCE); p.set(1, 2, 1, Blocks.OAK_FENCE); }
    }

    private static void mine(Painter p, OceanLayout l, Island i, RandomSource r) {
        int[] s = spot(l, i, r, r.nextDouble() * 6.28, 0.5); p.at(s[0], s[1], s[2], 0);
        int floor = 46 - s[1];
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = floor; y <= 3; y++) {
            boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
            if (y <= 0) p.set(x, y, z, edge ? y % 6 == 0 ? Blocks.OAK_LOG : Blocks.COBBLESTONE : y == floor ? Blocks.OAK_PLANKS : Blocks.AIR); else if (Math.abs(x) == 2 && Math.abs(z) == 2) p.set(x, y, z, Blocks.OAK_LOG); else p.set(x, y, z, y == 3 ? Blocks.OAK_SLAB : Blocks.AIR);
        }
        for (int y = floor + 1; y <= 0; y++) p.set(0, y, -1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        for (int d = 0; d < 4; d++) {
            p.at(s[0], s[1], s[2], d); int len = 10 + r.nextInt(6);
            for (int z = 2; z <= len; z++) for (int x = -1; x <= 1; x++) for (int y = floor + 1; y <= floor + 3; y++) p.set(x, y, z, Blocks.AIR);
            for (int z = 2; z <= len; z++) { for (int x = -1; x <= 1; x++) p.set(x, floor, z, Blocks.OAK_PLANKS); if (z % 4 == 0) { for (int y = 1; y <= 2; y++) { p.set(-1, floor + y, z, Blocks.OAK_FENCE); p.set(1, floor + y, z, Blocks.OAK_FENCE); } for (int x = -1; x <= 1; x++) p.set(x, floor + 3, z, Blocks.OAK_PLANKS); p.set(0, floor + 2, z, Blocks.AIR); p.set(-1, floor + 1, z + 1, Blocks.LANTERN); }
                if (r.nextInt(3) == 0) p.set(r.nextBoolean() ? -2 : 2, floor + 1 + r.nextInt(3), z, r.nextInt(12) == 0 ? Blocks.DIAMOND_ORE : r.nextInt(3) == 0 ? Blocks.COAL_ORE : Blocks.IRON_ORE); }
            p.chest(0, floor + 1, len, d == 0 ? Blocks.CHEST : Blocks.BARREL, d == 0 ? MAIN : SIDE);
        }
        // the tunnel behind the ladder cut away what its lowest rungs hang on
        p.at(s[0], s[1], s[2], 0); for (int y = floor + 1; y <= floor + 3; y++) p.set(0, y, -2, Blocks.OAK_LOG);
    }

    private static void outpost(Painter p, OceanLayout l, Island i, RandomSource r) {
        int[] s = spot(l, i, r, r.nextDouble() * 6.28, i.biome() == Biome.VOLCANIC ? 0.6 : 0.35); p.at(s[0], s[1], s[2], r.nextInt(4));
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            p.footing(x, 0, z, Blocks.COBBLESTONE); p.set(x, 0, z, Blocks.DARK_OAK_PLANKS);
            boolean edge = Math.abs(x) == 5 || Math.abs(z) == 5;
            for (int y = 1; y <= 4; y++) p.set(x, y, z, edge && y <= 3 - (x + z & 1) + 1 && !(z == 5 && Math.abs(x) <= 1) ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.AIR);
        }
        for (int y = 1; y <= 9; y++) for (int[] c : new int[][]{{-2, -4}, {2, -4}, {-2, -1}, {2, -1}}) p.set(c[0], y, c[1], Blocks.DARK_OAK_LOG);
        for (int x = -3; x <= 3; x++) for (int z = -5; z <= 0; z++) { p.set(x, 7, z, Blocks.DARK_OAK_PLANKS); if (Math.abs(x) == 3 || z == -5 || z == 0) p.set(x, 8, z, Blocks.DARK_OAK_FENCE); p.set(x, 10, z, Blocks.DARK_OAK_SLAB); }
        for (int y = 1; y <= 7; y++) p.set(1, y, -1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        for (int y = 11; y <= 14; y++) p.set(0, y, -2, Blocks.DARK_OAK_FENCE); p.box(1, 13, -2, 3, 14, -2, Blocks.BLACK_WOOL);
        p.chest(0, 8, -4, Blocks.CHEST, MAIN); p.chest(-4, 1, -4, Blocks.BARREL, SIDE); p.chest(4, 1, -4, Blocks.BARREL, SIDE); p.set(3, 1, 3, Blocks.CAMPFIRE); p.set(-4, 1, 2, Blocks.TARGET);
        p.mob(0, 1, 2, EntityType.PILLAGER); p.mob(-2, 1, 1, EntityType.PILLAGER); p.mob(0, 8, -2, EntityType.PILLAGER); p.mob(2, 1, 1, EntityType.VINDICATOR);
    }

    private static final int[][] STAIR = {{2, 0}, {2, 1}, {1, 1}, {1, 2}, {0, 2}, {-1, 2}, {-1, 1}, {-2, 1}, {-2, 0}, {-2, -1}, {-1, -1}, {-1, -2}, {0, -2}, {1, -2}, {1, -1}, {2, -1}};
    private static void lighthouse(Painter p, OceanLayout l, Island i, RandomSource r) {
        int[] s = spot(l, i, r, r.nextDouble() * 6.28, 0.62); p.at(s[0], s[1], s[2], 0); int tall = 19;
        for (int y = 0; y <= tall; y++) { double rad = 4.3 - y * 0.05;
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) { double d = Math.hypot(x, z); if (d > rad) continue; boolean shell = d > rad - 1.1;
                if (y == 0) p.footing(x, 0, z, Blocks.STONE_BRICKS);
                p.set(x, y, z, y == 0 || y == tall ? Blocks.STONE_BRICKS : shell ? z > 2 && x == 0 && y < 3 ? Blocks.AIR : y / 4 % 2 == 0 ? Blocks.WHITE_CONCRETE : Blocks.RED_CONCRETE : Blocks.AIR); } }
        // a spiral stair, one block up per step, that comes out through a hole in the lantern room's floor
        for (int y = 1; y < tall; y++) { int[] c = STAIR[(y + 4) % STAIR.length]; p.set(c[0], y, c[1], Blocks.STONE_BRICKS); if (y > tall - 4) p.set(c[0], tall, c[1], Blocks.AIR); }
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) { boolean e = Math.abs(x) == 2 || Math.abs(z) == 2; for (int y = 1; y <= 3; y++) p.set(x, tall + y, z, e && Math.abs(x) + Math.abs(z) < 4 ? y == 1 ? Blocks.AIR : Blocks.GLASS : e ? Blocks.STONE_BRICK_WALL : Blocks.AIR); p.set(x, tall + 4, z, Blocks.DEEPSLATE_TILES); }
        p.set(0, tall + 1, 0, Blocks.GLOWSTONE); p.set(0, tall + 2, 0, Blocks.GLOWSTONE);
        p.chest(1, tall + 1, 1, Blocks.CHEST, MAIN); p.chest(-2, 1, 0, Blocks.BARREL, SIDE);
    }

    private static void temple(Painter p, OceanLayout l, Island i, RandomSource r) {
        int[] s = spot(l, i, r, r.nextDouble() * 6.28, i.biome() == Biome.VOLCANIC ? 0.6 : 0.2); p.at(s[0], s[1], s[2], r.nextInt(4));
        boolean sand = i.biome() == Biome.DESERT; Block a = sand ? Blocks.SANDSTONE : Blocks.MOSSY_COBBLESTONE, b = sand ? Blocks.CHISELED_SANDSTONE : Blocks.MOSSY_STONE_BRICKS;
        for (int y = 0; y <= 6; y++) { int w = 8 - y; for (int x = -w; x <= w; x++) for (int z = -w; z <= w; z++) { if (y == 0) p.footing(x, 0, z, a); boolean room = y >= 1 && y <= 4 && Math.abs(x) <= 3 && Math.abs(z) <= 3, hall = y >= 1 && y <= 2 && x == 0 && z > 3; p.set(x, y, z, room || hall ? Blocks.AIR : r.nextInt(5) == 0 ? b : a); } }
        for (int[] c : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) { p.box(c[0], 1, c[1], c[0], 4, c[1], b); }
        p.set(0, 1, -2, b); p.set(-1, 1, -2, Blocks.SOUL_LANTERN); p.set(1, 1, -2, Blocks.SOUL_LANTERN); p.chest(0, 2, -2, Blocks.CHEST, MAIN); p.chest(-2, 1, 0, Blocks.CHEST, SIDE);
        // a simple guard against careless looting
        p.set(0, 0, -1, Blocks.TNT); p.set(0, 1, -1, Blocks.STONE_PRESSURE_PLATE);
        p.mob(2, 1, 0, EntityType.SKELETON);
    }
}
