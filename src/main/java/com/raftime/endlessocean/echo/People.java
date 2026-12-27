package com.raftime.endlessocean.echo;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.isles.Isle;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.schedule.Activity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.*;

/**
 * The people of our settlements are the sixty. For the game they stay ordinary villagers in everything; who somebody is stands as one word in the
 * saved data, and the client draws them accordingly. Needs nothing of the Echo Warrior mod.
 */
public final class People {
    private People() {}
    private static final String PERSON = "eoPerson", TITLE = "resident.endlessocean.";

    /** Which of the sixty this is, or null for everybody else. */
    public static String who(Entity e) { if (!(e instanceof Villager || e instanceof ZombieVillager)) return null; String s = e.getPersistentData().getString(PERSON); return s.isEmpty() || Cast.of(s) == null ? null : s; }

    /** Gives somebody who lives in a settlement of ours their person, once. all: the places of the island; q: their own. */
    public static void settle(ServerLevel l, String isle, List<Isle.Place> all, Isle.Place q, Villager v) {
        if (who(v) != null || v.isBaby()) return; String s = cast(l.getSeed(), isle, all).get(q.pos()); if (s == null) return;
        v.getPersistentData().putString(PERSON, s); Component c = v.getCustomName(); // a name tag of a player stays
        if (c == null || c.getContents() instanceof TranslatableContents t && t.getKey().startsWith(TITLE)) v.setCustomName(c == null ? Component.translatable("endlessocean.echo." + s + ".name") : Component.translatable("endlessocean.resident.named", Component.translatable("endlessocean.echo." + s + ".name"), c));
        PacketDistributor.sendToPlayersTrackingEntity(v, new Seen(v.getId(), s, "", 0));
    }
    /** Who sleeps in which bed of an island: those the design names first, everybody else drawn by the world's seed. Nobody twice. */
    public static Map<BlockPos, String> cast(long seed, String isle, List<Isle.Place> all) {
        List<Isle.Place> beds = new ArrayList<>(); for (Isle.Place p : all) if (p.kind().equals(com.raftime.endlessocean.isles.design2.Settlement.RESIDENT)) beds.add(p); beds.sort(Comparator.comparingLong(p -> p.pos().asLong()));
        Map<BlockPos, String> out = new HashMap<>(); List<String> left = new ArrayList<>(); for (Cast.Hero h : Cast.ALL) left.add(h.id());
        for (Isle.Place p : beds) { String[] a = p.arg().split("\\|", -1); if (a.length > 7 && left.remove(a[7])) out.put(p.pos(), a[7]); }
        Collections.shuffle(left, new Random(seed * 31 + isle.hashCode() * 0x9E3779B97F4A7C15L)); int n = 0; for (Isle.Place p : beds) if (!out.containsKey(p.pos()) && n < left.size()) out.put(p.pos(), left.get(n++)); return out;
    }

    // ---------------------------------------------------------------- at work

    /** Called now and then for whoever is near a player: hands move at the work place, as the trade asks. */
    public static void live(ServerLevel l, Villager v) {
        String s = who(v); if (s == null || v.isTrading() || v.isSleeping() || !v.getBrain().isActive(Activity.WORK)) return; var job = v.getBrain().getMemory(MemoryModuleType.JOB_SITE); if (job.isEmpty() || job.get().dimension() != l.dimension() || !job.get().pos().closerToCenterThan(v.position(), 2.4)) return;
        VillagerProfession p = v.getVillagerData().getProfession(); String move = p == VillagerProfession.ARMORER || p == VillagerProfession.TOOLSMITH || p == VillagerProfession.WEAPONSMITH || p == VillagerProfession.MASON || p.name().equals("shipwright") ? "hammer" : p == VillagerProfession.LIBRARIAN || p == VillagerProfession.CARTOGRAPHER ? "study" : "tend";
        PacketDistributor.sendToPlayersTrackingEntity(v, new Seen(v.getId(), s, move, 70));
    }

    // ---------------------------------------------------------------- to the clients

    public record Seen(int entity, String who, String move, int ticks) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(EndlessOcean.ID, "person"));
        public static final StreamCodec<FriendlyByteBuf, Seen> CODEC = StreamCodec.of((b, p) -> { b.writeVarInt(p.entity); b.writeUtf(p.who, 64); b.writeUtf(p.move, 16); b.writeVarInt(p.ticks); }, b -> new Seen(b.readVarInt(), b.readUtf(64), b.readUtf(16), b.readVarInt()));
        @Override public Type<Seen> type() { return TYPE; }
    }
    public static java.util.function.Consumer<Seen> client = p -> {};
    public static void register(RegisterPayloadHandlersEvent e) { e.registrar("1").playToClient(Seen.TYPE, Seen.CODEC, (p, c) -> client.accept(p)); }
    @SubscribeEvent public static void seen(PlayerEvent.StartTracking e) { if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Villager v && who(v) instanceof String s) PacketDistributor.sendToPlayer(p, new Seen(v.getId(), s, "", 0)); }

    /** Bitten and cured, somebody is still who they were. */
    @SubscribeEvent public static void changed(LivingConversionEvent.Post e) {
        String s = who(e.getEntity()); if (s == null || !(e.getOutcome() instanceof Villager || e.getOutcome() instanceof ZombieVillager)) return; var from = e.getEntity().getPersistentData(); var to = e.getOutcome().getPersistentData(); to.putString(PERSON, s); if (from.contains(Quests.DONE)) to.put(Quests.DONE, from.get(Quests.DONE).copy());
        for (String t : e.getEntity().getTags()) e.getOutcome().addTag(t); if (e.getOutcome() instanceof Villager v) PacketDistributor.sendToPlayersTrackingEntity(v, new Seen(v.getId(), s, "", 0));
    }
}
