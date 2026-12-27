package com.raftime.endlessocean.echo;

import com.google.gson.*;
import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * The last line in the trade list of each of our people: one thing they long for, against their own relic. It is only in the list a player is
 * looking at, never in the villager's own, so that prices, restocking and levels know nothing of it. Once for every player and villager.
 */
public final class Quests {
    private Quests() {}
    static final String DONE = "eoQuestDone";
    /** How the line tells the client what it is: no other trade gives experience 0, can be done once and hands over a relic of ours. */
    public static final int OPEN = 0, OWNED = 1, TRADED = 2;
    public static final class Offer extends MerchantOffer {
        final Villager from; final UUID who; final String person;
        Offer(Villager v, Player p, String person, Wish w, int state) { super(new ItemCost(w.item, w.count), Optional.empty(), new ItemStack(EchoReg.RELICS.get(person).get()), state == OPEN ? 0 : 1, 1, 0, 0, state); from = v; who = p.getUUID(); this.person = person; }
        @Override public boolean shouldRewardExp() { return false; }
    }
    /** What somebody asks for. */
    public record Wish(Item item, int count) {}
    private static Map<String, Wish> wishes;
    public static synchronized Map<String, Wish> wishes() {
        if (wishes != null) return wishes; Map<String, Wish> m = new LinkedHashMap<>();
        try (InputStream in = Quests.class.getResourceAsStream("/data/" + EndlessOcean.ID + "/echoes/quests.json")) {
            if (in != null) for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) { JsonObject o = e.getValue().getAsJsonObject(); ResourceLocation k = ResourceLocation.parse(o.get("item").getAsString()); if (Cast.of(e.getKey()) != null && BuiltInRegistries.ITEM.containsKey(k)) m.put(e.getKey(), new Wish(BuiltInRegistries.ITEM.get(k), o.has("count") ? o.get("count").getAsInt() : 1)); else com.mojang.logging.LogUtils.getLogger().warn("Nobody can bring {} what they ask for: {}", e.getKey(), k); }
        } catch (IOException | RuntimeException x) { com.mojang.logging.LogUtils.getLogger().warn("The wishes of the Echoes cannot be read", x); }
        return wishes = m;
    }

    /** The line for this player, or null: nobody of ours, no Echo Warrior, or nothing to ask for. */
    public static Offer line(AbstractVillager a, Player p) {
        if (!Join.ready() || !(a instanceof Villager v) || !(p instanceof ServerPlayer s)) return null; String who = People.who(v); Wish w = who == null ? null : wishes().get(who); return w == null ? null : new Offer(v, p, who, w, done(v, p) ? TRADED : owns(s, who) ? OWNED : OPEN);
    }
    static boolean done(Villager v, Player p) { for (Tag t : v.getPersistentData().getList(DONE, Tag.TAG_STRING)) if (t.getAsString().equals(p.getStringUUID())) return true; return false; }
    /** Only what is really there counts: whoever lost a relic may still earn it. */
    private static boolean owns(ServerPlayer p, String who) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) { ItemStack s = p.getInventory().getItem(i); Cast.Hero h = Heroes.of(s); if (h == null) h = Heroes.inside(s); if (h != null && h.id().equals(who)) return true; }
        for (ServerLevel l : p.getServer().getAllLevels()) if (!l.getEntities(EchoReg.ECHO.get(), e -> e instanceof Performer q && q.who().equals(who) && p.getUUID().equals(com.raftime.endlessocean.crew.Echoes.owner(e))).isEmpty()) return true; return false;
    }
    /** The trade has been made. True when it was a quest, and then nothing else of a trade is to happen. */
    public static boolean made(MerchantOffer o) {
        if (!(o instanceof Offer q)) return false; q.increaseUses(); ListTag l = q.from.getPersistentData().getList(DONE, Tag.TAG_STRING); l.add(StringTag.valueOf(q.who.toString())); q.from.getPersistentData().put(DONE, l);
        if (q.from.level() instanceof ServerLevel w) { if (w.getPlayerByUUID(q.who) instanceof ServerPlayer p) AnyEcho.learn(p, q.person); w.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, q.from.getX(), q.from.getY() + 1.2, q.from.getZ(), 24, .4, .6, .4, .03); w.playSound(null, q.from.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.NEUTRAL, .7f, 1.3f); } return true;
    }
    /** On the client: whether this line is somebody's quest. */
    public static boolean is(MerchantOffer o) { return o.getXp() == 0 && o.getMaxUses() == 1 && person(o.getResult()) != null; }
    public static String person(ItemStack s) { ResourceLocation k = BuiltInRegistries.ITEM.getKey(s.getItem()); return k.getNamespace().equals(EndlessOcean.ID) && k.getPath().endsWith("_relic") && Cast.of(k.getPath().substring(0, k.getPath().length() - 6)) != null ? k.getPath().substring(0, k.getPath().length() - 6) : null; }
}
