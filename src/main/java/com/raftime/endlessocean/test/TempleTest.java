package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.*;
import com.raftime.endlessocean.temple.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.*;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Plays every temple through with a stand-in player on a real server: wrong moves first, then the right ones, then looks into the chest. -Dendlessocean.templetest=true, .templetest.types=A,B */
public final class TempleTest {
    private static int checks, failed; private static long time = 1000;
    private static void check(String n, boolean ok, Object d) { checks++; if (!ok) failed++; System.out.println("[TEMPLETEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    /** The two legendaries each trial may give, never both. */
    static final Map<String, Set<String>> FINDS = Map.ofEntries(Map.entry("HEART_OF_THE_TIDE", Set.of("divers_crown", "undertow")), Map.entry("STORMSPIRE", Set.of("stormcaller", "gale")), Map.entry("DROWNED_FOUNDRY", Set.of("hull_plate", "mastfeller")), Map.entry("DIVERS_WELL", Set.of("divers_crown", "undertow")), Map.entry("CAUSEWAY", Set.of("wavewalkers", "long_arm")), Map.entry("REEF_VAULT", Set.of("reefsplitter", "old_faithful")), Map.entry("BROADSIDE_BASTION", Set.of("broadside", "tidebreaker")),
        Map.entry("PRISM_CHAPEL", Set.of("gale", "divers_crown")), Map.entry("SOWERS_STAIR", Set.of("mastfeller", "reefsplitter")), Map.entry("SALT_WEIGHHOUSE", Set.of("reefsplitter", "hull_plate")), Map.entry("MOTH_ARCHIVE", Set.of("wavewalkers", "undertow")), Map.entry("BELLOWS_OF_THE_SUN", Set.of("broadside", "stormcaller")));
    static final List<String> FIRST = List.of("HEART_OF_THE_TIDE", "STORMSPIRE", "DROWNED_FOUNDRY", "DIVERS_WELL", "CAUSEWAY", "REEF_VAULT", "BROADSIDE_BASTION");
    static String legend(ItemStack s) { var q = s.get(DataComponents.ITEM_NAME); return q != null && q.getContents() instanceof TranslatableContents x && x.getKey().startsWith("endlessocean.legend.") ? x.getKey().substring(20) : null; }
    /** Exactly one sure piece, at most one legendary and only of this trial's two, the Tidal Heart from the Heart alone. Null when all is well; what other mods add is no fault. */
    static String wrong(String n, Iterable<ItemStack> in) {
        int gear = 0, legends = 0, hearts = 0, other = 0; for (ItemStack s : in) { if (s.isEmpty()) continue; String g = legend(s); if (g != null) { legends++; if (!FINDS.get(n).contains(g)) return "holds " + g; } else if (s.is(com.raftime.endlessocean.Reg.TIDAL_HEART.get())) hearts += s.getCount(); else if (s.isDamageableItem() && s.isEnchanted()) gear++; else other++; }
        return gear < 1 || gear > 1 && !net.neoforged.fml.ModList.get().isLoaded("lootr") ? gear + " sure pieces" : legends > 1 ? legends + " legendaries" : hearts != (n.equals("HEART_OF_THE_TIDE") ? 1 : 0) ? hearts + " Tidal Hearts" : other < 1 ? "no supplies" : null;
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        ServerLevel l = e.getServer().overworld(); checks = failed = 0; Atlas a = Isles.of(l);
        if (a == null) check("ocean", false, "none"); else { spread(a); String only = System.getProperty("endlessocean.templetest.types", ""); for (String n : FIRST) if (only.isEmpty() || only.contains(n)) try { play(l, n); } catch (Throwable x) { x.printStackTrace(); check(n + " without an exception", false, x); } }
        System.out.println("[TEMPLETEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
    /** Where the temples lie on twenty charts: every kind within a day's sail, none on the doorstep. The share of all islands is PlaceTest's. */
    private static void spread(Atlas real) {
        int missing = 0, early = 0; double far = 0; StringBuilder w = new StringBuilder(); for (int s = 0; s < 20; s++) { Atlas a = s == 0 ? real : new Atlas(s * 7919L); Map<IsleType, Double> seen = new EnumMap<>(IsleType.class); for (Isle i : a.near(0, 0, 14000)) if (i.trial()) { double d = Math.hypot(i.x, i.z); seen.merge(i.type(), d, Math::min); if (d < 1000) early++; } int kinds = 0; for (String n : FIRST) { Double d = seen.get(IsleType.valueOf(n)); if (d != null) { kinds++; far = Math.max(far, d); } } if (kinds < FIRST.size()) { missing++; w.append(s).append(seen.keySet()).append(' '); } }
        check("each temple lies within 14,000 blocks on 20 charts", missing == 0, missing + " charts lack one " + w + ", farthest " + (int) far); check("no temple within 1,000 blocks", early == 0, early);
    }

    private static Trial t; private static FakePlayer f; private static ServerLevel l; private static Isle isle;
    private static void run(int n) { for (int i = 0; i < n; i++) t.tick(List.of(f), time++); }
    private static boolean until(int most, BooleanSupplier b) { for (int i = 0; i < most; i++) { if (b.getAsBoolean()) return true; run(1); } return b.getAsBoolean(); }
    private static void stand(BlockPos p) { f.setPos(p.getX() + .5, p.getY(), p.getZ() + .5); f.setOnGround(true); }
    private static List<BlockPos> hooks(String n) { List<BlockPos> o = new ArrayList<>(); for (Isle.Place p : isle.placesNow()) if (p.kind().equals(Anchor.HOOK) && (p.arg().equals(n) || p.arg().matches(n + "\\d+"))) o.add(p.pos()); return o; }
    private static BlockPos hook(String n) { return hooks(n).get(0); }
    private static boolean lamp(BlockPos p) { var b = l.getBlockState(p); return b.getBlock() instanceof CopperBulbBlock && b.getValue(CopperBulbBlock.LIT); }
    private static boolean use(BlockPos p) { return t.use(f, p, ItemStack.EMPTY); }
    private static boolean wet(BlockPos p) { return l.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER); }

    private static void play(ServerLevel level, String n) {
        l = level; isle = Temples.nearest(l, BlockPos.ZERO, n); if (isle == null) { check(n + " exists", false, "none within 14,000 blocks"); return; } isle.places(); long t0 = System.nanoTime(); int R = isle.size() / 2 >> 4;
        for (int x = (isle.x >> 4) - R; x <= (isle.x >> 4) + R; x++) for (int z = (isle.z >> 4) - R; z <= (isle.z >> 4) + R; z++) l.getChunk(x, z); System.out.printf("[TEMPLETEST] %s: chunks in %d ms%n", isle, (System.nanoTime() - t0) / 1000000);
        t = Temples.open(l, isle); check(n + " wakes", t != null, isle); if (t == null) return; f = FakePlayerFactory.getMinecraft(l); f.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); stand(new BlockPos(isle.x + 100, 90, isle.z)); run(41);
        int planks = 0; for (Isle.Place p : isle.placesNow()) if (p.kind().equals(Anchor.MOORING)) for (BlockPos q : BlockPos.betweenClosed(p.pos().offset(-4, -1, -4), p.pos().offset(4, 1, 4))) if (l.getBlockState(q).is(Blocks.OAK_PLANKS)) planks++; check(n + " has no raft of the drawing at its mooring", planks == 0, planks + " planks");
        int signs = 0, dumb = 0; for (Isle.Place p : isle.placesNow()) if (p.arg().startsWith("sign:")) { signs++; if (!(l.getBlockEntity(p.pos()) instanceof SignBlockEntity s) || !s.isWaxed() || s.getFrontText().getMessage(0, false).getString().isEmpty()) { dumb++; System.out.println("[TEMPLETEST] sign " + p + " is " + l.getBlockState(p.pos())); } } check(n + " inscriptions are written", signs > 1 && dumb == 0, signs + " signs, " + dumb + " blank"); StringBuilder hid = new StringBuilder(); for (Isle.Place p : t.inscriptions().all()) { String w = t.inscriptions().unread(p); if (!w.isEmpty()) hid.append(p.arg()).append(": ").append(w).append("; "); } check(n + " inscriptions can be read from four blocks away", hid.isEmpty(), hid + "" + t.inscriptions().cleared() + " blocks cleared by the temple");
        switch (n) { case "HEART_OF_THE_TIDE" -> heart(n); case "STORMSPIRE" -> spire(n); case "DROWNED_FOUNDRY" -> foundry(n); case "DIVERS_WELL" -> well(n); case "CAUSEWAY" -> causeway(n); case "REEF_VAULT" -> vault(n); default -> bastion(n); }
        check(n + " is won", t.won(), t.state()); loot(n, t.rewardAt());
        CompoundTag k = Temples.Book.of(l).save(new CompoundTag(), l.registryAccess()); check(n + " is remembered", k.getCompound(isle.id()).getBoolean("won"), k.getCompound(isle.id()));
    }
    private static void loot(String n, BlockPos p) {
        if (net.neoforged.fml.ModList.get().isLoaded("lootr")) { check(n + " chest is Lootr's own", l.getBlockState(p).getBlock().toString().contains("lootr:lootr_chest"), l.getBlockState(p)); return; } if (!(l.getBlockEntity(p) instanceof ChestBlockEntity c) || c.getLootTable() == null) { check(n + " chest", false, l.getBlockState(p) + " at " + p); return; } check(n + " chest can be opened", !l.getBlockState(p.above()).isRedstoneConductor(l, p.above()), l.getBlockState(p.above())); List<ItemStack> in = new ArrayList<>(); Set<String> got = new TreeSet<>();
        { c.unpackLootTable(f); for (int i = 0; i < c.getContainerSize(); i++) in.add(c.getItem(i)); }
        for (ItemStack s : in) if (!s.isEmpty()) got.add(legend(s) != null ? legend(s) : BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()); String bad = wrong(n, in); check(n + " chest holds what it should", bad == null, bad == null ? got : bad + " in " + got);
    }

    private static void heart(String n) {
        List<BlockPos> s = hooks("seal"); BlockPos low = s.get(0), deep = null; for (Isle.Place p : isle.placesNow()) if (p.kind().equals(Anchor.GUARD)) deep = p.pos(); use(low); check(n + " low seal sleeps while the water is up", !lamp(low), t.state());
        for (int i = 0; i < 3; i++) { BlockPos q = s.get(i); int k = i; boolean on = until(5000, () -> { use(q); return lamp(q); }); check(n + " seal " + (i + 1) + " lights at its tide", on, t.state()); if (k == 0) { check(n + " gallery drains at low water", l.getBlockState(deep).isAir(), l.getBlockState(deep));  } if (k == 2) check(n + " gallery drowns at high water", wet(deep), l.getBlockState(deep)); }
        BlockPos w = hook("tide"); int air = 0; for (int x = -4; x < 5; x++) for (int z = -4; z < 5; z++) for (int y = 1; y < 9; y++) { var b = l.getBlockState(w.offset(x, y, z)); if (b.isAir()) air++; } check(n + " the well fills without holes", air == 0, air + " pockets");
    }
    private static void spire(String n) {
        List<BlockPos> b = hooks("hoop"); check(n + " has bells", b.size() >= 3 && b.stream().allMatch(p -> l.getBlockEntity(p) instanceof BellBlockEntity), b.size()); use(b.get(1)); check(n + " upper hoop stays silent first", t.state().startsWith("bells 0"), t.state());
        f.setPos(b.get(0).getX() + 1.5, b.get(0).getY(), b.get(0).getZ() + .5); Set<Integer> bolts = new HashSet<>(); int sky = 0; for (BlockPos bell : b) for (BlockPos q : BlockPos.betweenClosed(bell.offset(-2, -2, -2), bell.offset(2, -2, 2))) if (l.canSeeSky(q.above()) && l.getBlockState(q).isAir() && !l.getBlockState(q.below()).isAir()) { sky++; f.setPos(q.getX() + .5, q.getY(), q.getZ() + .5); } until(1200, () -> { for (LightningBolt x : l.getEntitiesOfClass(LightningBolt.class, new AABB(f.blockPosition()).inflate(4))) bolts.add(x.getId()); return bolts.size() > 1; }); check(n + " lightning finds who stands outside", bolts.size() > 1, bolts.size() + " strikes, " + sky + " balconies under the sky");
        for (BlockPos q : b) use(q);
    }
    private static void foundry(String n) {
        List<BlockPos> h = hooks("hammer"); use(h.get(0)); check(n + " cold hammers do nothing", !lamp(h.get(0)), t.state()); use(hook("sluice")); check(n + " lava reaches the crucible", l.getFluidState(hook("crucible").offset(1, 0, 1)).is(net.minecraft.tags.FluidTags.LAVA), t.state()); check(n + " gate is gone", l.getBlockState(hook("gate.a")).isAir(), l.getBlockState(hook("gate.a")));
        BlockPos o = h.get(0); check(n + " a hammer falls", until(200, () -> l.getBlockState(o.offset(1, 1, 0)).is(Blocks.IRON_BLOCK) && l.getBlockState(o.offset(1, 5, 0)).isAir()), ""); use(o); check(n + " a lamp under the iron cannot be lit", !lamp(o), ""); for (BlockPos q : h) check(n + " hammer lamp", until(200, () -> { if (l.getBlockState(q.above()).isAir()) use(q); return lamp(q); }), q);
    }
    private static void well(String n) { List<BlockPos> b = hooks("air"); check(n + " has three bells of air", b.size() == 3 && b.stream().allMatch(p -> l.getBlockState(p.below()).isAir() && l.getBlockState(p.below(2)).isAir() && wet(p.below(3))), b); for (BlockPos q : b) { stand(q.below(3)); run(11); check(n + " lamp lights for a diver", lamp(q), t.state()); } }
    private static void causeway(String n) { List<BlockPos> b = hooks("tower"); stand(b.get(2).above()); run(41); check(n + " towers cannot be skipped", !lamp(b.get(2)), t.state()); for (BlockPos q : b) { stand(q.above()); check(n + " tower has room to stand", l.getBlockState(q.above()).isAir() && l.getBlockState(q.above(2)).isAir(), l.getBlockState(q.above())); run(5); check(n + " tower lights", lamp(q), t.state()); } }
    private static void vault(String n) {
        BlockPos h = hook("hatch"), k = hook("lock"); run(10); check(n + " hatch is open at low water", l.getBlockState(h).isAir(), l.getBlockState(h)); check(n + " hatch shuts when the water rises", until(4000, () -> l.getBlockState(h).is(Blocks.WAXED_OXIDIZED_COPPER)), t.state()); use(k); check(n + " lock wants a key", !t.won(), ""); use(hook("latch")); run(10); check(n + " latch lets you out", l.getBlockState(h).isAir(), ""); check(n + " hatch opens again at low water", until(9000, () -> t.state().contains("water 0") && l.getBlockState(h).isAir()), t.state());
        stand(hook("fishing").above()); ItemStack key = ItemStack.EMPTY; int casts = 0; while (key.isEmpty() && casts++ < 9) key = fished(); check(n + " the lagoon gives up a key", !key.isEmpty(), casts + " casts"); t.use(f, k, key); check(n + " the key is used up", key.isEmpty(), key);
    }
    private static ItemStack fished() { return t.fished(f); }
    private static void bastion(String n) {
        l.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); stand(hook("court")); run(41); List<Mob> m = men(); check(n + " garrison rises", m.size() >= 6, m.size() + " " + t.state()); run(60); check(n + " captain waits for the garrison", men().stream().noneMatch(x -> x.getTags().contains("eo_captain")), "");
        ServerPlayer hand = ShipTest.mock(l.getServer(), "Stormer"); hand.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); hand.setInvulnerable(false); StringBuilder w = new StringBuilder();
        for (Mob x : m.subList(0, Math.max(0, m.size() - 1))) { boolean by = x.hurt(l.damageSources().playerAttack(hand), 1000); String s = net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath() + " blow " + by + " leaves " + x.getHealth(); if (x.isAlive()) { boolean gone = x.hurt(l.damageSources().genericKill(), 1e9f); s += ", the void " + gone + " leaves " + x.getHealth() + (x.isAlive() ? " and it lives" : ""); } w.append(s).append("; "); }
        System.out.println("[TEMPLETEST] " + n + " garrison struck: " + w); run(41); Mob c = men().stream().filter(x -> x.getTags().contains("eo_captain")).findFirst().orElse(null); check(n + " captain comes out", c != null, t.state()); if (c != null) { check(n + " captain is on its feet in the keep", l.noCollision(c), c.position()); c.hurt(l.damageSources().playerAttack(hand), 1000); }
    }
    private static List<Mob> men() { return l.getEntitiesOfClass(Mob.class, new AABB(new BlockPos(isle.x, 70, isle.z)).inflate(130), x -> x.isAlive() && x.getTags().stream().anyMatch(s -> s.startsWith("eo_temple."))); }
}
