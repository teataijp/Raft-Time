package com.raftime.endlessocean.skill;

import java.util.*;

/** Small things made of cubes, drawn as pictures one cube thick: a and b are the two colours of the Echo, w white, d dark. They look to the right. */
final class Figures {
    private Figures() {}
    private static final Map<String, String[]> ALL = new HashMap<>();
    private static void f(String n, String... rows) { ALL.put(n, rows); }
    static String[] of(String n) { return ALL.getOrDefault(n, ALL.get("ball")); }
    static {
        f("ball", ".aa.", "abba", "abba", ".aa."); f("shot", "bw"); f("shell", ".bb.", "bwwb", ".bb."); f("drop", ".b.", "bwb", ".b."); f("puff", ".ww.", "wbbw", ".ww."); f("tracer", "bbww");
        f("mine", "..d..d..", "..dddd..", ".dabbad.", "ddbaabdd", ".dabbad.", "..dddd..", "..d..d..");
        f("kite", "...a...", "..aba..", ".aabaa.", "bbbbbbb", ".aabaa.", "..aba..", "...a...", "..b....", ".b.....", "..b....");
        f("fish", "a..aa..", "aaaabda", ".aaaaaa", "aaabba.", "a..a..."); f("page", "wwwww", "wdddw", "wwwww", "wdd.w", "wwwww");
        f("manta", "....aa.....", "..aaaaaa...", "daaaabbaaad", "..aaaaaa...", "....aa.....");
        f("ship", ".....b.......", "..wwwbwww....", ".wwwwbwwwww..", ".wwwwbwwwwww.", "..wwwbwwww...", ".....b.......", "a....b.....aa", "aaaaaaaaaaaa.", ".abababababa.", "..aaaaaaaaa..");
        f("cork", ".bb", "bbb", ".bb"); f("boat", "...w...", "..ww...", ".wwwb..", "a..b..a", "aaaaaaa", ".aaaaa."); f("flag", "daaaa.", "dabbaa", "daaaaa", "daaaa.", "d.....", "d.....");
        f("yarn", ".aaa.", "abbaa", "aabba", "babab", ".aaa."); f("bigfish", "a.....aaaaa....", "aa..aaaaaaaaa..", "aaaaaabbbbaawda", ".aaaabbbbbbaaaa", "aaaaaabbbbbbww.", "aa..aaaaaaaaaaa", "a.....aaaaa....", "........a......");
        f("planet", ".bbb.", "babbb", "aaaaa", "bbbab", ".bbb."); f("gull", "ww....ww", ".ww..ww.", "..wwww..", "...wwb.."); f("letter", "wwwwwww", "wawwwaw", "wwawaww", "wwwawww", "wwwwwww");
        f("rocket", "a.....", "aawwwb", "bawwwbb", "aawwwb", "a....."); f("sword", "....b.....", "ddddbwwwww", "....b....."); f("pawn", "..b..", ".bbb.", "..b..", ".bbb.", "..b..", ".bbb.", "bbbbb"); f("bee", ".ww..", "bdbdb", "bdbdb");
        f("plank", "aaaaaaaa", "abbbbbba"); f("planks", "aaaaaaaa", "abbbbbba"); f("banner", "dbbbbbbb", "dabaabab", "daabbaab", "daabbaab", "dabaabab", "daaaaaab", "daa.aab.", "d.......", "d.......", "d.......", "d.......", "d.......");
        f("crab", "b.......b", "bb.....bb", ".b.d.d.b.", "..aaaaa..", ".aaaaaaa.", "a.aaaaa.a", "a.a...a.a"); f("flame", "..b.", ".bw.", "bbwb", ".bb."); f("arrow", "a.....w.", "abbbbbww", "a.....w."); f("bag", ".bb.", "..b.", ".aaa", "aaaaa", "aabaa", "aaaaa", ".aaa.");
        f("balloon", "..aaaaa..", ".aabbbaa.", "aabbbbbaa", "aabbbbbaa", "aabbbbbaa", ".aabbbaa.", "..aabaa..", "...d.d...", "...ddd...", "...ddd..."); f("pennants", "dbbb...", "dbbbbb.", "dbbb...", "daaa...", "daaaaa.", "daaa...", "dww....", "dwwww..", "d......", "d......");
        f("lifebelt", ".awwa.", "a....a", "w....w", "w....w", "a....a", ".awwa."); f("jelly", "..aaa..", ".abbba.", "aabbbaa", "aaaaaaa", ".b.b.b.", ".b.b.b.", "b..b..b", "...b..."); f("lamp", "..d..", ".ddd.", ".bwb.", ".bwb.", ".bwb.", ".ddd."); f("bow", "abbbw"); f("note", ".b", ".b", "bb"); f("flask", ".w.", ".b.", "bab", "bbb"); f("coral", "ab"); f("ice", "ab");
    }
}
