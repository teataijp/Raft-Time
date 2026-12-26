package com.raftime.endlessocean.isles.build;

import java.util.*;

/**
 * A beam that runs level through a hall and turns at mirrors. Eight headings: 0 east, 2 south, 4 west, 6 north, odd ones between them.
 * A mirror has eight poses; pose t faces 22.5 degrees times t and shines on both sides. No Minecraft here: the design proves its puzzle with the very rule the trial plays by.
 */
public final class Light {
    private Light() {}
    public static final int[][] D = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
    /** Heading after a mirror. Struck edge on, the beam runs past, though the mirror has seen it. */
    public static int turn(int heading, int pose) { return Math.floorMod(pose - heading + 4, 8); }
    /** The pose that sends a beam from one heading to another. */
    public static int pose(int from, int to) { return Math.floorMod(to + from - 4, 8); }

    @FunctionalInterface public interface Clear { boolean at(int x, int z); }
    /** corners: where the beam starts, turns and ends. hit: numbers of the mirrors it met, in order. end 0 stopped by a wall, 1 in the eye, 2 lost in the distance. */
    public record Ray(List<int[]> corners, List<Integer> hit, int end) {
        public boolean reaches(int mirrors) { return end == 1 && new HashSet<>(hit).size() == mirrors; }
        /** The next cell, the one that stopped the beam. */
        public int[] last() { return corners.get(corners.size() - 1); }
    }
    /** mirrors: {x, z, pose}. */
    public static Ray run(int x, int z, int heading, int[][] mirrors, int[] eye, Clear clear, int far) {
        List<int[]> c = new ArrayList<>(); List<Integer> hit = new ArrayList<>(); c.add(new int[]{x, z});
        for (int step = 0; step < far; step++) {
            int px = x, pz = z; x += D[heading][0]; z += D[heading][1];
            if (x == eye[0] && z == eye[1]) { c.add(new int[]{x, z}); return new Ray(c, hit, 1); } int m = -1; for (int i = 0; i < mirrors.length; i++) if (mirrors[i][0] == x && mirrors[i][1] == z) m = i;
            if (m >= 0) { int next = turn(heading, mirrors[m][2]); hit.add(m); if (next == heading) continue; c.add(new int[]{x, z}); if (hit.size() > 12 || next == Math.floorMod(heading + 4, 8)) return new Ray(c, hit, 0); heading = next; continue; }
            boolean pinched = heading % 2 == 1 && !clear.at(px, z) && !clear.at(x, pz); if (!clear.at(x, z) || pinched) { c.add(new int[]{px, pz}); return new Ray(c, hit, 0); }
        }
        c.add(new int[]{x, z}); return new Ray(c, hit, 2);
    }
}
