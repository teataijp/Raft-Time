package com.raftime.endlessocean.skill;

import com.google.gson.*;
import com.raftime.endlessocean.EndlessOcean;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** What an Echo can do: its basic attack and three skills. Read once from the mod itself, the same on both sides. */
public final class Kit {
    /** cooldown in ticks, 0 for a passive skill; look is what the client draws. */
    public record Skill(String id, boolean active, int cooldown, List<Step> steps, List<Step> look, String sound, String act, String use, float reach) {
        public boolean does(String block) { for (Step s : steps) if (s.block.equals(block)) return true; return false; }
    }
    public final String id, name; public final int number; public final int[] colours; public final Step basic; public final List<Skill> skills;
    private Kit(String id, int number, JsonObject o) {
        this.id = id; this.number = number; name = o.get("name").getAsString(); basic = new Step(o.getAsJsonObject("basic"));
        JsonArray c = o.getAsJsonArray("colours"); colours = new int[]{Integer.parseInt(c.get(0).getAsString(), 16), Integer.parseInt(c.get(1).getAsString(), 16)};
        List<Skill> l = new ArrayList<>(); for (JsonElement e : o.getAsJsonArray("skills")) { JsonObject s = e.getAsJsonObject(); boolean a = s.get("kind").getAsString().equals("active");
            List<Step> steps = steps(s, "steps"); l.add(new Skill(s.get("id").getAsString(), a, a ? s.get("cooldown").getAsInt() * 20 : 0, steps, steps(s, "look"), text(s, "sound"), text(s, "act"), text(s, "use"), s.has("reach") ? s.get("reach").getAsFloat() : reach(steps))); }
        skills = List.copyOf(l);
    }
    private static String text(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsString() : ""; }
    private static List<Step> steps(JsonObject o, String k) { List<Step> l = new ArrayList<>(); if (o.has(k)) o.getAsJsonArray(k).forEach(x -> l.add(new Step(x.getAsJsonObject()))); return List.copyOf(l); }
    /** From how far a skill is worth starting when the data does not say. */
    private static float reach(List<Step> steps) {
        float r = 0; for (Step s : steps) { if (s.is("on", "foe")) r = Math.max(r, 6); float n = s.has("range") ? s.num("range") : s.has("length") ? s.num("length") * 0.8f : s.num("radius") * 0.75f + s.num("ahead"); r = Math.max(r, n); } return r == 0 ? 4 : r;
    }

    private static Map<String, Kit> all; private static List<Kit> order;
    private static synchronized void read() {
        if (all != null) return; Map<String, Kit> m = new LinkedHashMap<>();
        try (InputStream in = Kit.class.getResourceAsStream("/data/" + EndlessOcean.ID + "/echo_skills.json"); Reader r = new InputStreamReader(Objects.requireNonNull(in, "echo_skills.json"), StandardCharsets.UTF_8)) {
            for (var e : JsonParser.parseReader(r).getAsJsonObject().entrySet()) m.put(e.getKey(), new Kit(e.getKey(), m.size(), e.getValue().getAsJsonObject()));
        } catch (IOException e) { throw new UncheckedIOException(e); }
        order = List.copyOf(m.values()); all = m;
    }
    public static Kit of(String id) { read(); return all.get(id); }
    public static Kit of(int number) { read(); return number < 0 || number >= order.size() ? null : order.get(number); }
    public static List<Kit> all() { read(); return order; }
}
