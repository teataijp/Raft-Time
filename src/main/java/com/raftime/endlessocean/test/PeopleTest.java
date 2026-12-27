package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.echo.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.design2.Settlement;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** The people of the settlements (-Dendlessocean.peopletest=true): who lives where, their quests, what a bite and a cure leave of them, and our relics under the brush. */
public final class PeopleTest {
    private PeopleTest() {}
    private static int checks, failed, wait = 100; private static boolean built; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static final Vec3 AT = new Vec3(8.5, 150, 8.5); private static Villager v; private static ZombieVillager z;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); script(); } for (ServerPlayer q : srv.getPlayerList().getPlayers()) if (q.connection != null) q.connection.resetPosition(); if (wait-- > 0) return;
        if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }
    private static Villager villager() {
        Villager q = EntityType.VILLAGER.create(l); q.moveTo(AT.x + 2, AT.y, AT.z, 0, 0); q.setNoAi(true); q.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.LIBRARIAN, 5)); q.setVillagerXp(250); MerchantOffers o = new MerchantOffers(); o.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.BREAD), 12, 2, .05f)); o.add(new MerchantOffer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD), 12, 2, .05f)); q.setOffers(o); l.addFreshEntity(q); return q;
    }
    private static List<Isle.Place> beds(int n, String named) { List<Isle.Place> out = new ArrayList<>(); for (int i = 0; i < n; i++) out.add(new Isle.Place(Settlement.RESIDENT, new BlockPos(i * 3, 64, 7), "librarian|librarian|temperate|1,0,0|" + i + "|" + (i == 3 && named != null ? "||" + named : ""), 0)); return out; }
    private static MerchantMenu open() { p.closeContainer(); v.setTradingPlayer(null); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.interactOn(v, InteractionHand.MAIN_HAND); return p.containerMenu instanceof MerchantMenu m ? m : null; }
    private static int relics(String who) { int n = 0; for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(EchoReg.RELICS.get(who).get())) n++; return n; }

    private static void script() {
        step(0, "world", () -> {
            srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); for (int x = -12; x <= 12; x++) for (int q = -12; q <= 12; q++) l.setBlock(BlockPos.containing(AT).offset(x, -1, q), Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16); p = ShipTest.mock(srv, "Guest"); p.setGameMode(GameType.SURVIVAL); p.teleportTo(l, AT.x, AT.y, AT.z, 0, 0); l.getChunkSource().move(p); System.out.println("[XTEST] note joined " + Join.ready() + " " + Join.why());
            List<Isle.Place> b = beds(60, "tansy_rivet"); Map<BlockPos, String> m = People.cast(7, "x", b); check("sixty beds, sixty people, nobody twice", m.size() == 60 && new HashSet<>(m.values()).size() == 60, m.size() + ""); check("a person the design names lives where it says", "tansy_rivet".equals(m.get(b.get(3).pos())), m.get(b.get(3).pos())); List<Isle.Place> r = new ArrayList<>(b); Collections.shuffle(r); check("the same at every look, others elsewhere", m.equals(People.cast(7, "x", r)) && !m.equals(People.cast(7, "y", b)) && !m.equals(People.cast(8, "x", b)), "");
        });
        step(40, "moving in", () -> {
            List<Isle.Place> b = beds(4, null); v = villager(); v.setCustomName(Component.translatable("resident.endlessocean.cartographer")); String own = v.getOffers().size() + ""; People.settle(l, "x", b, b.get(1), v); String who = People.who(v); check("somebody of an old world gets a person and keeps the trade", who != null && v.getVillagerData().getLevel() == 5 && v.getOffers().size() == 2 && v.getVillagerXp() == 250, who + " " + own); check("and a name of their own with it", v.getCustomName().getString().contains(", "), v.getCustomName().getString()); People.settle(l, "y", b, b.get(2), v); check("once and for all", who.equals(People.who(v)), People.who(v)); v.discard();
            v = villager(); v.setCustomName(Component.literal("Bob")); People.settle(l, "x", b, b.get(1), v); check("a name tag of a player stays", v.getCustomName().getString().equals("Bob") && People.who(v) != null, v.getCustomName().getString()); v.discard();
            v = villager(); MerchantMenu m = open(); check("a villager of any other place has no quest", People.who(v) == null && m != null && m.getOffers().size() == 2, m == null ? "no menu" : m.getOffers().size() + ""); p.closeContainer(); v.discard();
            check("everybody has a wish, no two alike", Quests.wishes().size() == 60 && Quests.wishes().values().stream().map(Quests.Wish::item).distinct().count() == 60, Quests.wishes().size() + "");
        });
        for (Cast.Hero h : Cast.ALL) step(2, h.id(), () -> quest(h.id()));
        step(5, "bitten", () -> { p.getInventory().clearContent(); v = villager(); v.getPersistentData().putString("eoPerson", "brin_tallow"); v.addTag("endlessocean.resident"); z = v.convertTo(EntityType.ZOMBIE_VILLAGER, false); net.neoforged.neoforge.event.EventHooks.onLivingConvert(v, z); check("a bite does not make them forget who they are", "brin_tallow".equals(People.who(z)), People.who(z) + ""); });
        step(5, "cured", () -> { if (l.getEntity(z.getUUID()) == null) z = (ZombieVillager) l.getEntitiesOfClass(ZombieVillager.class, p.getBoundingBox().inflate(10)).stream().findFirst().orElse(z); try { var f = ZombieVillager.class.getDeclaredMethod("finishConversion", ServerLevel.class); f.setAccessible(true); f.invoke(z, l); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); } Villager c = l.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(10)).stream().findFirst().orElse(null); if (c != null && c.getType() != EntityType.VILLAGER) { System.out.println("[XTEST] note a mod of the pack put " + c + " in the place of the cured one"); c.discard(); return; } check("and cured they are back", c != null && "brin_tallow".equals(People.who(c)) && c.getTags().contains("endlessocean.resident"), c + ""); if (c != null) c.discard(); });
        if (Join.ready()) { step(5, "brush", PeopleTest::brush); step(20, "sites", PeopleTest::sites);
            // and by itself, the way it goes in play: somebody is on an island for a while
            step(1, "ashore", () -> { srv.tickRateManager().setTickRate(200); isle = Isles.of(l).start(); p.setGameMode(GameType.CREATIVE); p.setInvulnerable(true); for (int x = -7; x <= 7; x++) for (int q = -7; q <= 7; q++) l.setChunkForced((isle.x >> 4) + x, (isle.z >> 4) + q, true); p.teleportTo(l, isle.x, 120, isle.z, 0, 0); p.setNoGravity(true); l.getChunkSource().move(p); });
            for (int i = 0; i < 80; i++) step(200, "dig", () -> { ticks += 200; if (!digs().isEmpty()) while (!STEPS.isEmpty() && STEPS.peek()[1].equals("dig")) STEPS.poll(); });
            step(1, "found", () -> { var d = digs(); check("the mod lays a dig site on the spawn island by itself", !d.isEmpty(), d.size() + " brushable blocks after " + ticks + " ticks: " + d.stream().limit(8).toList()); }); }
    }

    private static Isle isle; private static int ticks;
    /** Every block of an Echo Warrior site in the chunks round the island. */
    private static List<String> digs() {
        List<String> out = new ArrayList<>(); for (int x = -9; x <= 9; x++) for (int q = -9; q <= 9; q++) { var c = l.getChunkSource().getChunkNow((isle.x >> 4) + x, (isle.z >> 4) + q); if (c != null) for (var b : c.getBlockEntities().values()) if (b instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity) { String t = b.saveWithoutMetadata(l.registryAccess()).getString("LootTable"); if (t.startsWith("echo_warrior")) out.add(b.getBlockPos().toShortString() + " " + t.substring(t.lastIndexOf('/') + 1)); } } return out;
    }

    private static void quest(String who) {
        p.getInventory().clearContent(); v = villager(); v.getPersistentData().putString("eoPerson", who); MerchantMenu m = open(); if (m == null) { check(who + " trades", false, p.containerMenu + ""); v.discard(); return; }
        if (!Join.ready()) { check(who + ": without Echo Warrior they trade and ask for nothing", m.getOffers().size() == 2, m.getOffers().size() + ""); p.closeContainer(); v.discard(); return; }
        MerchantOffers o = m.getOffers(); MerchantOffer q = o.get(o.size() - 1); boolean last = o.size() == 3 && Quests.is(q) && !q.isOutOfStock() && who.equals(Quests.person(q.getResult())); CompoundTag t = new CompoundTag(); v.saveWithoutId(t); int saved = t.getCompound("Offers").getList("Recipes", Tag.TAG_COMPOUND).size(), xp = v.getVillagerXp();
        Quests.Wish w = Quests.wishes().get(who); m.getSlot(0).set(new ItemStack(w.item(), w.count())); m.slotsChanged(m.getSlot(0).container); ItemStack shown = m.getSlot(2).getItem().copy(); m.clicked(2, 0, ClickType.QUICK_MOVE, p); int got = relics(who); boolean paid = m.getSlot(0).getItem().isEmpty(); int orbs = l.getEntitiesOfClass(ExperienceOrb.class, v.getBoundingBox().inflate(6)).size();
        m.getSlot(0).set(new ItemStack(w.item(), w.count())); m.slotsChanged(m.getSlot(0).container); m.clicked(2, 0, ClickType.QUICK_MOVE, p); int twice = relics(who); m.getSlot(0).set(ItemStack.EMPTY); p.closeContainer(); p.getInventory().clearContent();
        m = open(); MerchantOffer again = m.getOffers().get(m.getOffers().size() - 1); boolean grey = again.isOutOfStock() && again.getDemand() == Quests.TRADED; p.closeContainer(); boolean plain = v.getOffers().size() == 2; v.discard();
        // somebody else of the same person: open although the relic has been lost, closed while it is carried
        v = villager(); v.getPersistentData().putString("eoPerson", who); boolean free = !end(open()).isOutOfStock(); p.closeContainer(); p.getInventory().setItem(5, new ItemStack(EchoReg.RELICS.get(who).get())); MerchantOffer owned = end(open()); boolean shut = owned.isOutOfStock() && owned.getDemand() == Quests.OWNED; p.closeContainer(); v.discard();
        check(who + "'s quest", last && saved == 2 && !shown.isEmpty() && got == 1 && paid && orbs == 0 && twice == 1 && grey && plain && free && shut && v.getVillagerXp() == xp, "last line " + last + ", saved offers " + saved + ", result " + shown + ", relics " + got + " then " + twice + ", paid " + paid + ", experience orbs " + orbs + ", closed afterwards " + grey + ", own list untouched " + plain + ", open again elsewhere " + free + ", closed while carried " + shut);
    }
    private static MerchantOffer end(MerchantMenu m) { return m.getOffers().get(m.getOffers().size() - 1); }

    private static void brush() {
        for (String c : new String[]{"roman", "viking"}) for (double share : new double[]{1, 0}) {
            EOConfig.DIG_SHARE.set(share); var table = srv.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("echo_warrior", "archaeology/battlefield_common_" + c))); var ps = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, AT).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.ARCHAEOLOGY); int theirs = 0, ours = 0, more = 0; Set<String> who = new HashSet<>();
            for (int i = 0; i < 5000; i++) { var f = table.getRandomItems(ps); if (f.size() != 1) more++; for (ItemStack s : f) { ResourceLocation k = BuiltInRegistries.ITEM.getKey(s.getItem()); if (!k.getPath().endsWith("_relic")) continue; if (k.getNamespace().equals("endlessocean")) { ours++; who.add(k.getPath()); } else theirs++; } }
            check(c + " dig sites, 5,000 blocks, share " + share, Math.abs(theirs - 370) < 75 && (share == 0 ? ours == 0 : Math.abs(ours - 370) < 75) && more == 0, theirs + " of the mod's own relics, " + ours + " of ours, " + who.size() + " different people, " + more + " finds of more or less than one thing"); } EOConfig.DIG_SHARE.set(1.0);
    }
    /** Whether the mod finds ground for its sites on our islands: its own search, asked for each island near the start. */
    private static void sites() {
        try {
            Class<?> c = Class.forName("com.yuriscat.echowarrior.compat.world.BattlefieldSystem1211"), d = Class.forName("com.yuriscat.echowarrior.compat.world.BattlefieldSavedData1211"); var get = d.getMethod("get", ServerLevel.class); Object data = get.invoke(null, l); var surface = c.getDeclaredMethod("naturalSurface", ServerLevel.class, int.class, int.class); surface.setAccessible(true); var tag = net.minecraft.tags.TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("echo_warrior", "has_battlefield_ruin")); var safe = Arrays.stream(c.getDeclaredMethods()).filter(m -> m.getName().equals("isSafeSite")).findFirst().orElseThrow(); safe.setAccessible(true);
            int islands = 0, able = 0; for (Isle i : Isles.of(l).near(0, 0, 3000)) { if (islands++ >= 3) break; int land = 0, biome = 0, refs = 0, good = 0; Map<String, Integer> names = new TreeMap<>(); int r = (int) Math.min(i.size() / 2, 120);
                for (int x = -r; x <= r; x += 12) for (int q = -r; q <= r; q += 12) { var chunk = l.getChunk(i.x + x >> 4, i.z + q >> 4); BlockPos s = (BlockPos) surface.invoke(null, l, i.x + x, i.z + q); if (s == null || s.getY() < 63) continue; land++; var b = l.getBiome(s); names.merge(b.unwrapKey().map(k -> k.location().getPath()).orElse("?"), 1, Integer::sum); if (b.is(tag)) biome++; if (!chunk.getAllReferences().isEmpty()) refs++; if ((Boolean) safe.invoke(null, l, data, s, 6)) good++; }
                if (good > 0) able++; System.out.println("[XTEST] note " + i + ": " + land + " places with ground, " + biome + " in a biome the mod likes, " + refs + " in a chunk with a structure, " + good + " good for a site; " + names); }
            System.out.println("[XTEST] note the mod could dig on " + able + " of " + Math.min(3, islands) + " islands");
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
