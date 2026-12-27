package com.raftime.endlessocean.echo;

import com.google.gson.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The sixty people, as far as their numbers go. No Minecraft class is touched here: Echo Warrior's list of heroes is made very early, and
 * asks for them then. The file is made by tools/echoes/pack.py.
 */
public final class Cast {
    private Cast() {}
    /** family: what they fight with, for the movement of a blow; duty: what they do best aboard. */
    public record Hero(String id, int number, String name, double health, double attack, double armor, double speed, double steady, int interval, String family, String duty) {}
    public static final int SKILLS = 3;
    public static final List<Hero> ALL = read(); private static final Map<String, Hero> BY_ID = new HashMap<>(); static { for (Hero h : ALL) BY_ID.put(h.id, h); }
    public static Hero of(String id) { return BY_ID.get(id); }

    private static List<Hero> read() {
        List<Hero> out = new ArrayList<>();
        try (InputStream in = Cast.class.getResourceAsStream("/data/endlessocean/echoes/cast.json")) {
            for (JsonElement e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject(); out.add(new Hero(o.get("id").getAsString(), o.get("number").getAsInt(), o.get("name").getAsString(), o.get("health").getAsDouble(), o.get("attack").getAsDouble(), o.get("armor").getAsDouble(), o.get("speed").getAsDouble(), o.get("steady").getAsDouble(), o.get("interval").getAsInt(), o.get("family").getAsString(), o.get("duty").getAsString()));
            }
        } catch (IOException | RuntimeException x) { throw new IllegalStateException("the cast of Echoes cannot be read", x); }
        return List.copyOf(out);
    }
}
