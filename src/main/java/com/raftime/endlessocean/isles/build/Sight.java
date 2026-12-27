package com.raftime.endlessocean.isles.build;

import java.util.*;

/** What must be free so that a sign can be read: the two blocks before it and the line from the eyes of somebody four blocks away. Shared by the drawing, the running temple and the tests. */
public final class Sight {
    private Sight() {}
    /** Blocks away from the sign, blocks up. */
    public static final int[][] SPACE = {{1, 0}, {1, 1}, {2, 0}, {2, 1}, {3, 1}, {4, 1}};
    /** North, east, south, west as x and z, and the rotation of a standing sign that looks there. */
    public static final int[][] WAY = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}}; private static final String[] NAME = {"north", "east", "south", "west"}; private static final int[] TURN = {8, 12, 0, 4};
    /** The number a sign's hook carries as its r; 0 in drawings made before there was one. */
    public static int code(int way, boolean wall) { return way + (wall ? 21 : 1); }
    /** Index into WAY, or -1 when the code says nothing. */
    public static int way(int code) { return code >= 1 && code <= 4 ? code - 1 : code >= 21 && code <= 24 ? code - 21 : -1; }
    public static boolean wall(int code) { return code >= 21; }
    public static int turn(int way) { return TURN[way]; }
    public static String name(int way) { return NAME[way]; }
    /** The way called north, east, south or west. */
    public static int of(String name) { for (int i = 0; i < 4; i++) if (NAME[i].equals(name)) return i; throw new IllegalArgumentException(name); }
    /** Inscriptions of a drawing that are not there, look another way than their hook says, or have something in their reading space, or stand in a trench of the ground. Water does not hide a sign; old drawings, whose hooks say nothing, are passed over. */
    public static List<String> hidden(Volume v) {
        List<String> o = new ArrayList<>(); for (Anchor a : v.anchors) {
            int w = way((int) a.r()); if (!a.kind().equals(Anchor.HOOK) || !a.arg().startsWith("sign:") || w < 0) continue; int c = v.cell(a.x(), a.z()), y = a.y() + v.sea; String t = v.blocks.get(c * v.ny + y); if (t == null || !t.contains(wall((int) a.r()) ? "_wall_sign[facing=" + NAME[w] + "," : "_sign[rotation=" + TURN[w] + ",")) { o.add("read: " + a.arg().substring(5) + " has no sign"); continue; }
            StringBuilder b = new StringBuilder(); for (int[] e : SPACE) { int i = v.cell(a.x() + WAY[w][0] * e[0], a.z() + WAY[w][1] * e[0]) * v.ny + y + e[1]; String q = v.blocks.get(i); if (q == null ? v.v[i] != 0 && v.v[i] != Mat.WATER.id : !q.contains("air") && !q.contains("water[") && !q.contains("_sign[")) b.append(' ').append(e[0]).append('/').append(e[1]).append(' ').append(q == null ? Mat.of(v.v[i] & 255).name() : q.replaceAll("\\[.*", "")); } int ditch = 0; for (int e = 0; e < 3; e++) for (int s = -1; s < 2; s += 2) { int q = v.cell(a.x() + WAY[w][0] * e - WAY[w][1] * s, a.z() + WAY[w][1] * e + WAY[w][0] * s) * v.ny + y; if (Mat.kind(v.v[q] & 255) == 1 && v.tag[q] != Volume.BUILT) ditch++; }
            if (ditch > 4) o.add("read: " + a.arg().substring(5) + " stands in a trench, only its top shows from beside"); if (b.length() > 0) o.add("read: " + a.arg().substring(5) + " behind" + b);
        }
        return o;
    }
}
