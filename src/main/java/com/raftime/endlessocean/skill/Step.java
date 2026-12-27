package com.raftime.endlessocean.skill;

import com.google.gson.*;

import java.util.*;

/** One building block with its parameters, or a part of one, such as what a hit does. Numbers are looked up often, so they are read once. */
public final class Step implements Look {
    public static final Step NONE = new Step(new JsonObject());
    public final String block; private final Map<String, float[]> nums = new HashMap<>(); private final Map<String, String> words = new HashMap<>(); private final Map<String, Step> parts = new HashMap<>(); private final List<Step> turn = new ArrayList<>();
    Step(JsonObject o) {
        for (var e : o.entrySet()) { JsonElement v = e.getValue();
            if (v.isJsonObject()) parts.put(e.getKey(), new Step(v.getAsJsonObject()));
            else if (v.isJsonArray()) { JsonArray a = v.getAsJsonArray(); if (a.size() > 0 && a.get(0).isJsonObject()) a.forEach(x -> turn.add(new Step(x.getAsJsonObject()))); else { float[] f = new float[a.size()]; for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat(); nums.put(e.getKey(), f); } }
            else if (v.getAsJsonPrimitive().isString()) words.put(e.getKey(), v.getAsString()); else nums.put(e.getKey(), new float[]{v.getAsFloat()});
        }
        block = words.getOrDefault("do", "");
    }
    public boolean has(String k) { return nums.containsKey(k) || words.containsKey(k) || parts.containsKey(k); }
    public float num(String k, float or) { float[] f = nums.get(k); return f == null || f.length == 0 ? or : f[0]; }
    public float num(String k) { return num(k, 0); }
    /** The second of two numbers. */
    public float second(String k, float or) { float[] f = nums.get(k); return f == null || f.length < 2 ? or : f[1]; }
    /** A value that grows with the level: [base, for each level]. */
    public float grown(String k, int level) { float[] f = nums.get(k); return f == null ? 0 : f.length < 2 ? f[0] : f[0] + f[1] * level; }
    public int ticks(String k, float or) { return Math.round(num(k, or) * 20); }
    public String word(String k) { return words.getOrDefault(k, ""); }
    public boolean is(String k, String v) { return v.equals(words.get(k)); }
    public Step part(String k) { return parts.getOrDefault(k, NONE); }
    public List<Step> turn() { return turn; }
    public Set<String> keys() { return nums.keySet(); }
    public boolean empty() { return nums.isEmpty() && words.isEmpty() && parts.isEmpty() && turn.isEmpty(); }
}
