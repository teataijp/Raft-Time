package com.raftime.endlessocean.isles.design;

import com.raftime.endlessocean.isles.build.*;
import static com.raftime.endlessocean.isles.build.Grid.*;
import static com.raftime.endlessocean.isles.build.Mat.*;

/** Not an island for players: a low wooded hill that has one of everything the engine promises. It only exists in worlds started with -Dendlessocean.isletest=true. */
public final class ProvingGround implements Blueprint {
    @Override public Volume build(long seed) {
        final int n = 180; Volume I = new Volume(n, 70, seed, 24); I.pal = "test"; I.temp = .02; I.humid = .6; // dark forest: trees push in from everywhere
        double[] h = I.field((x, z, c) -> { double d = hypot(x, z); return d < 62 ? 14 - .16 * d : 4 - (d - 62) * .9; }); I.edit(h, (v, x, z, c) -> Math.max(v, -21));
        // a stream in steps to the east, a lava run to the west, both open at the sides on purpose
        I.edit(h, (v, x, z, c) -> Math.abs(z) < 2 && x > 6 && x < 60 ? Math.floor(v / 3) * 3 - 1 : Math.abs(z) < 2.5 && x < -6 && x > -60 ? Math.floor(v / 4) * 4 - 1 : v); I.ground(h); I.skin(GRASS, Opt.o()); I.flood(); int[] f = I.floor();
        for (int c = 0; c < I.n2; c++) { double x = I.X[c], z = I.Z[c]; if (Math.abs(z) < 2 && x > 6 && x < 60 && f[c] + 1 >= I.sea) I.set(c, f[c] + 1, WATER); if (Math.abs(z) < 2.5 && x < -6 && x > -60 && f[c] + 1 >= I.sea) I.set(c, f[c] + 1, LAVA); }
        // a dry built room under water with a door frame of stone, and a tide well of still water in a built shaft
        I.built(() -> { I.box(66, -9, 20, 76, -3, 30, BRICK); I.box(67, -8, 21, 75, -4, 29, AIR); I.box(0, 8, 30, 6, 18, 36, BRICK, true, true); I.box(1, 9, 31, 5, 15, 35, WATER); });
        I.chest(70, -8, 25, "secret"); I.chest(3, 19, 38, "main"); I.built(() -> I.box(1, 5, 37, 5, 18, 39, PLANKS)); I.chest(-3, 16, -20, "side"); I.built(() -> I.box(-6, 9, -23, 0, 15, -17, STONE));
        // exact blocks in a row on that platform
        String[] s = {"minecraft:oak_stairs[facing=east,half=top]", "minecraft:bell[attachment=floor,facing=north]", "minecraft:oak_sign[rotation=4]", "minecraft:waxed_copper_bulb[lit=true]", "minecraft:barrel[facing=up]", "minecraft:stone_brick_wall[up=true]"};
        for (int i = 0; i < s.length; i++) I.block(-6 + i, 16, -22, s[i], BRICK); I.block(-1, 16, -18, "minecraft:iron_door[half=lower,facing=south]", IRON); I.block(-1, 17, -18, "minecraft:iron_door[half=upper,facing=south]", IRON);
        // two boxes that must stay as drawn, one of plain ground and one of open water
        I.protect(-40, -20, 20, -16, 40, 44); I.protect(-20, -20, -84, 4, 6, -70); I.bare((x, z, c) -> x > 0);
        I.landing(0, 58, 8); I.label(0, 0, "Top"); I.mustWalk("landing to the top", 0, 58, 0, 6, 6); return I;
    }
}
