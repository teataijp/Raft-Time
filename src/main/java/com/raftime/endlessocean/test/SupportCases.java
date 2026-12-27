package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.build.*;

import java.util.*;
import java.util.function.Consumer;

/** Small scenes with one mistake each, and the same things built properly: the support audit has to tell them apart. Runs without Minecraft too. */
public final class SupportCases {
    private SupportCases() {}
    private static final String M = "minecraft:";
    private static Volume isle(Consumer<Volume> f) { Volume v = new Volume(80, 70, 1, 20); v.ground(v.field((x, z, c) -> Math.hypot(x, z) < 26 ? 3 : -12)); v.flood(); f.accept(v); return v; }
    /** Things on the flat top: y 3 is the first air layer there. */
    private static void put(Volume v, int x, int y, int z, String s) { v.block(x, y, z, M + s, Mat.PLANKS); }
    private static void rock(Volume v, int x, int y, int z) { v.set(v.cell(x, z), y + v.sea, Mat.STONE); }
    private static final Map<String, Consumer<Volume>> WRONG = new LinkedHashMap<>(), RIGHT = new LinkedHashMap<>();
    static {
        WRONG.put("loose", v -> put(v, 0, 9, 0, "oak_planks"));
        WRONG.put("loose ", v -> { put(v, 0, 3, 0, "oak_log"); put(v, 1, 4, 0, "oak_log"); }); // a corner is no contact
        WRONG.put("lamp without hold", v -> put(v, 0, 9, 0, "lantern[hanging=true]"));
        WRONG.put("lamp without hold ", v -> { put(v, 0, 3, 0, "oak_planks"); put(v, 1, 3, 0, "wall_torch[facing=west]"); });
        WRONG.put("chain without an anchor", v -> { put(v, 0, 3, 0, "oak_planks"); put(v, 0, 4, 0, "oak_planks"); put(v, 1, 6, 0, "chain[axis=y]"); });
        WRONG.put("ladder without hold", v -> put(v, 0, 3, 0, "ladder[facing=east]"));
        WRONG.put("no such state", v -> put(v, 0, 3, 0, "anvil[facing=x]"));
        WRONG.put("sign covered", v -> { put(v, 0, 3, 0, "oak_sign[rotation=0]"); put(v, 0, 3, 2, "stone"); });
        WRONG.put("sign or banner without hold", v -> put(v, 0, 5, 0, "oak_wall_sign[facing=north]"));
        WRONG.put("half a door", v -> put(v, 0, 3, 0, "oak_door[facing=east,half=lower,hinge=left,open=false]"));
        WRONG.put("half a bed", v -> { put(v, 0, 3, 0, "red_bed[facing=east,part=foot]"); put(v, 0, 3, 1, "red_bed[facing=east,part=head]"); });
        WRONG.put("chest cannot open", v -> { put(v, 0, 3, 0, "chest[facing=north]"); put(v, 0, 4, 0, "oak_planks"); put(v, 1, 3, 0, "oak_planks"); put(v, 1, 4, 0, "oak_planks"); });
        WRONG.put("will fall", v -> { put(v, 0, 3, 0, "oak_log"); put(v, 0, 4, 0, "oak_log"); put(v, 0, 5, 0, "oak_log"); put(v, 1, 5, 0, "gravel"); });
        WRONG.put("leaves without a branch", v -> put(v, 0, 12, 0, "oak_leaves"));
        WRONG.put("plant on the wrong ground", v -> { put(v, 0, 3, 0, "stone_bricks"); put(v, 0, 4, 0, "poppy"); });
        WRONG.put("vine without a wall", v -> put(v, 0, 4, 0, "vine[north=true]"));
        WRONG.put("rock in mid-air", v -> { for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) for (int y = 40; y < 43; y++) rock(v, x, y, z); });
        WRONG.put("thin hold of an overhang", v -> { for (int y = 3; y < 20; y++) for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) rock(v, x, y, z); for (int x = 6; x < 12; x++) rock(v, x, 18, 3); for (int x = 12; x < 20; x++) for (int z = 0; z < 8; z++) for (int y = 15; y < 21; y++) rock(v, x, y, z); });
        WRONG.put("thin stem", v -> { for (int y = 3; y < 8; y++) rock(v, 0, y, 0); for (int y = 8; y < 16; y++) for (int x = -4; x < 5; x++) for (int z = -4; z < 5; z++) rock(v, x, y, z); });
        WRONG.put("too heavy for its chains", v -> { for (int y = 3; y < 20; y++) put(v, 0, y, 0, "oak_log[axis=y]"); for (int x = 1; x < 9; x++) put(v, x, 19, 0, "oak_planks"); put(v, 8, 18, 0, "chain[axis=y]"); for (int x = 5; x < 12; x++) for (int z = -3; z < 4; z++) put(v, x, 17, z, "stone_bricks"); });
        RIGHT.put("a lamp under a beam", v -> { for (int y = 3; y < 8; y++) put(v, 0, y, 0, "oak_log[axis=y]"); put(v, 1, 7, 0, "oak_planks"); put(v, 1, 6, 0, "chain[axis=y]"); put(v, 1, 5, 0, "lantern[hanging=true]"); });
        RIGHT.put("a sign with its back to a wall", v -> { put(v, 0, 3, 0, "oak_sign[rotation=4]"); put(v, 1, 3, 0, "stone"); put(v, -5, 3, 0, "stone"); });
        RIGHT.put("a hung deck", v -> { for (int y = 3; y < 9; y++) put(v, 0, y, 0, "oak_log[axis=y]"); for (int x = 1; x < 6; x++) put(v, x, 8, 0, "oak_planks"); put(v, 2, 7, 0, "chain[axis=y]"); put(v, 5, 7, 0, "chain[axis=y]"); for (int x = 2; x < 6; x++) put(v, x, 6, 0, "oak_slab[type=top]"); });
        RIGHT.put("door, bed, ladder, chest", v -> { put(v, 0, 3, 0, "oak_door[facing=east,half=lower,hinge=left,open=false]"); put(v, 0, 4, 0, "oak_door[facing=east,half=upper,hinge=left,open=false]"); put(v, 4, 3, 0, "red_bed[facing=east,part=foot]"); put(v, 5, 3, 0, "red_bed[facing=east,part=head]"); put(v, 8, 3, 0, "oak_log"); put(v, 9, 3, 0, "ladder[facing=east]"); put(v, 12, 3, 0, "chest[facing=south]"); put(v, 12, 4, 0, "oak_slab[type=top]"); put(v, 13, 3, 0, "oak_log"); put(v, 13, 4, 0, "oak_log"); });
        RIGHT.put("tree and flower", v -> { for (int y = 3; y < 9; y++) put(v, 0, y, 0, "oak_log[axis=y]"); for (int x = -2; x < 3; x++) for (int z = -2; z < 3; z++) if (x != 0 || z != 0) put(v, x, 8, z, "oak_leaves"); put(v, 6, 2, 0, "grass_block"); put(v, 6, 3, 0, "poppy"); });
        RIGHT.put("an arch", v -> { for (int y = 3; y < 12; y++) for (int z = -3; z < 4; z++) for (int x = -13; x < 14; x++) if (Math.abs(x) > 7 || y > 7) rock(v, x, y, z); });
    }
    /** What the audit gets wrong; empty is right. */
    public static List<String> mistakes() {
        List<String> bad = new ArrayList<>(); WRONG.forEach((k, f) -> { List<Support.Finding> l = Check.audit(isle(f)); if (l.stream().noneMatch(q -> q.must() && q.kind().equals(k.trim()))) bad.add("missed: " + k + " " + l); }); RIGHT.forEach((k, f) -> { List<Support.Finding> l = Check.audit(isle(f)); if (!l.isEmpty()) bad.add("false alarm: " + k + " " + l); });
        for (String k : List.of("loose", "lamp without hold", "chain without an anchor", "ladder without hold", "leaves without a branch", "plant on the wrong ground", "vine without a wall")) { Volume v = isle(WRONG.get(k)); List<Support.Finding> l = Support.mend(v); if (!l.isEmpty() || !Check.audit(v).isEmpty()) bad.add("not mended: " + k + " " + l); }
        for (String k : List.of("half a door", "chest cannot open", "thin stem")) if (Support.mend(isle(WRONG.get(k))).isEmpty()) bad.add("mended what it must leave: " + k); return bad;
    }
    public static int cases() { return WRONG.size() + RIGHT.size() + 10; }
    public static void main(String[] a) { List<String> bad = mistakes(); bad.forEach(System.out::println); System.out.println(cases() + " cases, " + bad.size() + " wrong"); }
}
