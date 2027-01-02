package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.AmmoType;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.entity.ShipProjectile;
import com.raftime.endlessocean.loot.CoinLoot;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import com.raftime.endlessocean.ship.Upgrades.Kind;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.Supplier;

/**
 * Gold coins, upgrade papers and what they do to a ship (-Dendlessocean.upgradetest=true): the numbers, every way to click papers in and out,
 * guns, hull, crew, real sailing at 0 to 100 speed papers with people and animals on deck, and what is left when she is lost.
 * A second start on the same world checks that the papers were saved. -Dendlessocean.upgradetest.only=sailing does one part.
 */
public final class UpgradeTest {
    private UpgradeTest() {}
    private static MinecraftServer srv; private static ServerLevel l; private static volatile long ticks; private static int checks, failed; private static ServerPlayer a, mate; private static Vec3 sea; private static volatile Runnable each;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static String f(double v) { return String.format(Locale.ROOT, "%.2f", v); }
    private static <T> T get(Supplier<T> s) { return srv.submit(s).join(); }
    private static void on(Runnable q) { srv.submit(q).join(); }
    private static void ticks(int n) throws InterruptedException { long until = ticks + n; while (ticks < until) Thread.sleep(1); }
    private interface Part { void run() throws Exception; }
    private static final String ONLY = System.getProperty("endlessocean.upgradetest.only", "");
    private static void part(String n, Part q) { if (!ONLY.isEmpty() && !List.of(ONLY.split(",")).contains(n)) return; try { q.run(); } catch (Throwable t) { t.printStackTrace(); check(n, false, "threw " + t); } each = null; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (srv == null) { srv = e.getServer(); l = srv.overworld(); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMIES.set(false); srv.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, srv); Thread t = new Thread(UpgradeTest::script, "upgrade test"); t.setDaemon(true); t.start(); }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition(); Runnable r = each; if (r != null) try { r.run(); } catch (Throwable x) { x.printStackTrace(); check("every tick", false, x + ""); each = null; } ticks++;
    }
    private static void script() {
        try {
            if (Fleet.of(l).all().stream().anyMatch(v -> v.name.equals("Ledger"))) { again(); return; }
            if (ONLY.equals("voyage") && java.nio.file.Files.exists(marks())) { voyageAgain(); return; }
            check("as released, all 100 speed papers work", EOConfig.SPEED_CALM.getDefault() == 100, EOConfig.SPEED_CALM.getDefault() + ""); EOConfig.SPEED_CALM.set(100); numbers(); part("coins", UpgradeTest::coins); on(() -> sea = ClientDemo.openSea(l)); a = get(() -> ShipTest.mock(srv, "Anna")); mate = get(() -> ShipTest.mock(srv, "Mate")); on(() -> { for (ServerPlayer p : List.of(a, mate)) { p.setGameMode(GameType.SURVIVAL); p.setInvulnerable(true); p.setNoGravity(true); } }); at(sea); settle();
            part("menu", UpgradeTest::menu); part("strength", UpgradeTest::strength); part("lost", UpgradeTest::lost); EOConfig.SPEED_CALM.set(HOLD); if (ONLY.isEmpty() || ONLY.contains("sailing")) if (Arrays.stream(SPEEDS).anyMatch(n -> n == 25)) part("sailing", UpgradeTest::manned); part("sailing", UpgradeTest::sailing); part("sailing", UpgradeTest::look); if (ONLY.contains("calm")) part("calm", UpgradeTest::calm); if (ONLY.contains("newsea")) part("newsea", UpgradeTest::newsea); if (ONLY.contains("taken")) part("taken", UpgradeTest::taken); if (ONLY.contains("voyage")) part("voyage", UpgradeTest::voyage); if (ONLY.contains("pace")) part("pace", UpgradeTest::pace); if (ONLY.contains("held")) part("held", UpgradeTest::held); if (ONLY.contains("echo")) part("echo", UpgradeTest::echo); if (ONLY.contains("anchor")) part("anchor", UpgradeTest::anchor); part("rocks", UpgradeTest::rocks); part("saved", UpgradeTest::saved);
        } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); }
        finally { each = null; System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.execute(() -> srv.halt(false)); }
    }
    private static Vec3 here; private static void at(Vec3 p) { here = p; on(() -> { for (ServerPlayer q : List.of(a, mate)) { q.teleportTo(l, p.x, 85, p.z, 0, 0); l.getChunkSource().move(q); } }); }
    /** Waits until the sea around is there and alive. */
    private static boolean there; private static void settle() throws Exception { there = true; for (int i = 0; i < 400; i++) { ticks(10); if (i == 100 || i == 250) { note("no sea at " + here + " after " + i / 2 + " s: Anna is at " + a.position() + ", counted in chunk section " + a.getLastSectionPos() + ", alive where she is " + get(() -> l.isPositionEntityTicking(a.blockPosition())) + "; put there again"); at(here); } if (get(() -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!l.isPositionEntityTicking(BlockPos.containing(here.x + x * 16, 63, here.z + z * 16))) return false; return true; })) return; } there = false; try { look(here, "slow sea"); } catch (Exception e) { note(e + ""); } note("the sea at " + here + " was slow to come: " + get(() -> { int alive = 0, there = 0; for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { BlockPos p = BlockPos.containing(here.x + x * 16, 63, here.z + z * 16); if (l.isPositionEntityTicking(p)) alive++; if (l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null) there++; } return there + " of 49 chunks there, " + alive + " alive, " + l.getChunkSource().getPendingTasksCount() + " tasks waiting"; }) + get(() -> { StringBuilder b = new StringBuilder(); int n = 0; for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { var c = new ChunkPos(BlockPos.containing(here.x + x * 16, 63, here.z + z * 16)); if (!l.isPositionEntityTicking(c.getMiddleBlockPosition(63)) && n++ % 9 == 0) b.append("; ").append(c).append(" ").append(l.getChunkSource().getChunkDebugData(c).replace('\n', ' ')); } return b.toString(); })); }

    // ---------------------------------------------------------------- numbers

    private static void numbers() {
        for (Kind k : Kind.values()) { StringBuilder b = new StringBuilder(); for (int n : new int[]{0, 1, 10, 100, 1000}) b.append(n).append(": +").append(f(100 * Upgrades.bonus(k, n))).append("%  "); note(k + " " + b); }
        boolean flat = true; for (Kind k : List.of(Kind.CANNON, Kind.HULL, Kind.CREW)) for (int n : new int[]{0, 1, 10, 100, 1000, 1000000}) flat &= Math.abs(Upgrades.bonus(k, n) - n * .05) < 1e-6; check("guns, hull and crew gain five percent a paper, without end", flat, "");
        for (int n = 0; n <= 100; n++) flat &= Math.abs(Upgrades.bonus(Kind.SPEED, n) - n * .025) < 1e-9; check("speed gains 2.5 percent a paper up to 100", flat && Upgrades.bonus(Kind.SPEED, 101) == Upgrades.bonus(Kind.SPEED, 100), "100 papers " + f(100 * Upgrades.bonus(Kind.SPEED, 100)) + "%");
        EOConfig.SPEED_CALM.set(25); check("held back in the config, papers beyond the number are taken but add nothing", Math.abs(Upgrades.bonus(Kind.SPEED, 100) - .625) < 1e-9 && Math.abs(Upgrades.bonus(Kind.SPEED, 10) - .25) < 1e-9 && Upgrades.most(Kind.SPEED) == 100, f(100 * Upgrades.bonus(Kind.SPEED, 100)) + "%"); EOConfig.SPEED_CALM.set(0); check("held at none, they are taken and kept but add nothing", Upgrades.bonus(Kind.SPEED, 100) == 0 && Upgrades.most(Kind.SPEED) == 100 && Upgrades.works(Kind.SPEED) == 0, ""); EOConfig.SPEED_CALM.set(100);
    }

    // ---------------------------------------------------------------- coins

    private static int[] roll(String table, int n) {
        LootTable t = srv.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table))); int with = 0, all = 0, most = 0;
        for (int i = 0; i < n; i++) { int c = 0; for (ItemStack s : t.getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST))) if (s.is(Reg.GOLD_COIN.get())) c += s.getCount(); if (c > 0) with++; all += c; most = Math.max(most, c); } return new int[]{with, all, most};
    }
    private static void coins() {
        for (String t : List.of("endlessocean:chests/main", "endlessocean:chests/side", "endlessocean:chests/secret", "endlessocean:chests/wreck", "endlessocean:chests/wreck_main", "endlessocean:chests/enemy_captain_1", "minecraft:chests/simple_dungeon", "minecraft:chests/village/village_weaponsmith", "minecraft:chests/shipwreck_treasure", "minecraft:chests/end_city_treasure", "minecraft:chests/nether_bridge")) { int[] r = get(() -> roll(t, 1500)); check("coins in " + t, r[0] > 1500 * .29 && r[0] < 1500 * .39 && r[2] <= 3, r[0] + " of 1500 chests, " + r[1] + " coins, at most " + r[2]); }
        List<String> trials = new ArrayList<>(), chests = new ArrayList<>(); on(() -> srv.reloadableRegistries().get().registryOrThrow(Registries.LOOT_TABLE).keySet().forEach(k -> { if (k.toString().startsWith("endlessocean:chests/temple/")) trials.add(k.toString()); if (CoinLoot.holds(k)) chests.add(k.toString()); }));
        int bad = 0; for (String t : trials) bad += get(() -> roll(t, 60))[0]; check("no trial ever pays coins", trials.size() >= 7 && bad == 0, trials.size() + " trials, " + bad + " with coins"); note(chests.size() + " chest tables can hold coins");
        List<ItemStack> in = new ArrayList<>(Collections.nCopies(9, new ItemStack(Items.GOLD_INGOT))); in.set(4, new ItemStack(Items.GOLD_BLOCK)); CraftingInput g = CraftingInput.of(3, 3, in); ItemStack made = get(() -> srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, g, l).map(r -> r.value().assemble(g, l.registryAccess())).orElse(ItemStack.EMPTY)); check("a gold block among eight ingots makes a coin", made.is(Reg.GOLD_COIN.get()) && made.getCount() == 1, made + ""); check("coins and papers stack to 64", made.getMaxStackSize() == 64 && Arrays.stream(Kind.values()).allMatch(k -> k.item().getDefaultMaxStackSize() == 64), "");
    }

    // ---------------------------------------------------------------- the tab

    private static Vessel boat(ServerPlayer p, Vec3 at) { return ClientDemo.boat(l, p, at, 15, 7, 3, true); }
    private static void wheel(Vessel v) { l.setBlock(v.core.offset(0, 3, -4), ClientDemo.wheel(), 3); }
    private static ShipMenu menu(ServerPlayer p, Vessel v) { Vec3 w = Ships.toWorld(v.sub(l).logicalPose(), Vec3.atBottomCenterOf(v.core.offset(0, 3, -5))); p.closeContainer(); p.setPos(w); ShipControl.operate(p, v.core.offset(0, 3, -4)); CrewNet.act(p, CrewNet.Act.MENU); return p.containerMenu instanceof ShipMenu m ? m : null; }
    private static void click(ServerPlayer p, int slot, int button, ClickType t) { p.containerMenu.clicked(slot, button, t, p); p.containerMenu.broadcastChanges(); }
    private static ItemStack paper(Kind k, int n) { return new ItemStack(k.item(), n); }
    private static long papers(ServerPlayer p, Vessel v, Kind k) { long n = Upgrades.count(v, k); for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(k.item())) n += p.getInventory().getItem(i).getCount(); if (p.containerMenu.getCarried().is(k.item())) n += p.containerMenu.getCarried().getCount(); for (Entity e : l.getAllEntities()) if (e instanceof ItemEntity i && i.isAlive() && i.getItem().is(k.item())) n += i.getItem().getCount(); return n; }
    private static void menu() throws Exception {
        Vessel v = get(() -> boat(a, sea)); ticks(5); on(() -> wheel(v)); ticks(40);
        on(() -> {
            ShipMenu m = menu(a, v); check("the menu opens", m != null, ""); int first = m.slots.size() - 4, bar = first - 9; m.clickMenuButton(a, 301); var inv = a.getInventory(); inv.clearContent();
            inv.setItem(0, paper(Kind.SPEED, 64)); click(a, bar, 0, ClickType.PICKUP); click(a, first, 1, ClickType.PICKUP); check("a right click puts one in", Upgrades.count(v, Kind.SPEED) == 1 && m.getCarried().getCount() == 63, Upgrades.count(v, Kind.SPEED) + ""); click(a, first, 0, ClickType.PICKUP); check("a left click the rest", Upgrades.count(v, Kind.SPEED) == 64 && m.getCarried().isEmpty(), "");
            inv.setItem(0, paper(Kind.SPEED, 64)); click(a, bar, 0, ClickType.PICKUP); click(a, first, 0, ClickType.PICKUP); check("the 101st speed paper stays in the hand", Upgrades.count(v, Kind.SPEED) == 100 && m.getCarried().getCount() == 28, Upgrades.count(v, Kind.SPEED) + " aboard, " + m.getCarried().getCount() + " in hand"); click(a, bar, 0, ClickType.PICKUP); click(a, bar, 0, ClickType.QUICK_MOVE); check("and in the bag on a shift-click", Upgrades.count(v, Kind.SPEED) == 100 && inv.countItem(Kind.SPEED.item()) == 28, inv.countItem(Kind.SPEED.item()) + ""); check("the tab promises nothing more", m.book().papers().next().get(0) == 0, "");
            inv.setItem(1, paper(Kind.HULL, 5)); click(a, bar + 1, 0, ClickType.PICKUP); click(a, first, 0, ClickType.PICKUP); check("a slot takes only its own kind", m.getCarried().getCount() == 5 && Upgrades.count(v, Kind.HULL) == 0, ""); click(a, first + 2, 0, ClickType.PICKUP); check("and the hull paper goes to the hull", Upgrades.count(v, Kind.HULL) == 5, "");
            for (int r = 0; r < 16; r++) { inv.setItem(2, paper(Kind.CANNON, 64)); click(a, bar + 2, 0, ClickType.QUICK_MOVE); } check("a thousand and more go in by shift-click", Upgrades.count(v, Kind.CANNON) == 1024 && inv.getItem(2).isEmpty(), Upgrades.count(v, Kind.CANNON) + ""); check("the slot shows a stack, the book the number", m.getSlot(first + 1).getItem().getCount() == 64 && m.book().papers().count().get(1) == 1024, "");
            var b = m.book().papers(); check("the tab tells what there is and what the next one brings", Math.abs(b.now().get(1) - 51.2) < 1e-6 && Math.abs(b.next().get(1) - .05) < 1e-9 && Math.abs(b.now().get(0) - 2.5) < 1e-9, b + "");
            inv.setItem(3, paper(Kind.CREW, 7)); click(a, first + 3, 3, ClickType.SWAP); check("a number key puts a stack in", Upgrades.count(v, Kind.CREW) == 7 && inv.getItem(3).isEmpty(), ""); click(a, first + 3, 3, ClickType.SWAP); check("and takes it out", Upgrades.count(v, Kind.CREW) == 0 && inv.getItem(3).getCount() == 7, "");
            click(a, first + 1, 0, ClickType.PICKUP); check("out come at most 64", m.getCarried().getCount() == 64 && Upgrades.count(v, Kind.CANNON) == 960, ""); click(a, first + 1, 0, ClickType.PICKUP); click(a, first + 1, 0, ClickType.QUICK_MOVE); check("also into the bag", Upgrades.count(v, Kind.CANNON) == 960 && inv.countItem(Kind.CANNON.item()) == 64, "");
            inv.setItem(4, new ItemStack(Reg.NETHERITE_HULL.get())); click(a, bar + 4, 0, ClickType.QUICK_MOVE); check("on this tab nothing slips into the slots of the other", Fittings.fitted(v).isEmpty(), ""); m.clickMenuButton(a, 300); for (int i = 0; i < 36; i++) if (inv.getItem(i).is(Reg.NETHERITE_HULL.get())) { click(a, i < 9 ? bar + i : bar - 36 + i, 0, ClickType.QUICK_MOVE); break; } check("on the first tab it does", Fittings.armoured(v), ""); m.clickMenuButton(a, 301);
            // thousands of wild clicks: nothing may be lost or doubled
            click(a, first, 0, ClickType.QUICK_MOVE); long[] had = new long[4]; for (Kind k : Kind.values()) had[k.ordinal()] = papers(a, v, k); Random r = new Random(7); ClickType[] t = {ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW, ClickType.PICKUP_ALL, ClickType.QUICK_CRAFT}; int wild = 0; boolean over = false;
            for (int i = 0; i < 6000; i++) { int s = r.nextInt(3) == 0 ? first + r.nextInt(4) : r.nextInt(8) == 0 ? -999 : bar - 27 + r.nextInt(36); ClickType c = t[r.nextInt(t.length)]; if (s < 0 && c != ClickType.PICKUP && c != ClickType.QUICK_CRAFT) continue; click(a, s, c == ClickType.SWAP ? r.nextInt(9) : c == ClickType.QUICK_CRAFT ? r.nextInt(3) + 4 * r.nextInt(2) : r.nextInt(2), c); wild++; for (int q = 0; q < inv.getContainerSize(); q++) over |= inv.getItem(q).getCount() > 64; over |= Upgrades.count(v, Kind.SPEED) > 100; }
            boolean same = true; StringBuilder d = new StringBuilder(); for (Kind k : Kind.values()) { long now = papers(a, v, k); same &= now == had[k.ordinal()]; d.append(k).append(' ').append(had[k.ordinal()]).append(" to ").append(now).append("  "); } check("wild clicking loses and doubles nothing", same && !over, wild + " clicks, " + d); m.setCarried(ItemStack.EMPTY); a.closeContainer(); ShipControl.leave(a);
            // somebody of the same team
            if (ModList.get().isLoaded("ftbteams")) note("teams are FTB's here; the mate is checked without them"); else {
                Upgrades.set(l, v, Kind.HULL, 10); var team = l.getScoreboard().addPlayerTeam("crew1"); l.getScoreboard().addPlayerToTeam("Anna", team); l.getScoreboard().addPlayerToTeam("Mate", team); ShipMenu q = menu(mate, v); check("a mate can open it", q != null, "allied " + Teams.allied(a.getUUID(), mate.getUUID())); if (q == null) return;
                mate.getInventory().clearContent(); mate.getInventory().setItem(0, paper(Kind.HULL, 3)); click(mate, bar, 0, ClickType.QUICK_MOVE); check("a mate may add papers", Upgrades.count(v, Kind.HULL) == 13, ""); click(mate, first + 2, 0, ClickType.PICKUP); click(mate, first + 2, 0, ClickType.QUICK_MOVE); click(mate, first + 2, 1, ClickType.SWAP); click(mate, first + 2, 1, ClickType.THROW); check("but not take any", Upgrades.count(v, Kind.HULL) == 13 && q.getCarried().isEmpty() && mate.getInventory().countItem(Kind.HULL.item()) == 0, Upgrades.count(v, Kind.HULL) + "");
            }
            mate.closeContainer(); ShipControl.leave(mate); a.getInventory().clearContent(); mate.getInventory().clearContent();
        });
        on(() -> { List<Entity> lying = new ArrayList<>(); for (Entity e : l.getAllEntities()) if (e instanceof ItemEntity) lying.add(e); lying.forEach(Entity::discard); Shipyard.dissolve(l, v); });
    }

    // ---------------------------------------------------------------- guns, hull and crew

    private static float shot(Vessel v, LivingEntity x) { x.setHealth(x.getMaxHealth()); x.invulnerableTime = 0; ShipProjectile s = new ShipProjectile(Reg.PROJECTILE.get(), l); s.launch(a, AmmoType.IRON_SHOT, x.position().add(-2, 1, 0), new Vec3(3, 0, 0), v.core); l.addFreshEntity(s); for (int i = 0; i < 4 && !s.isRemoved(); i++) s.tick(); return x.getMaxHealth() - x.getHealth(); }
    private static void strength() throws Exception {
        Vessel v = get(() -> boat(a, sea)); ticks(40); Mob x = get(() -> { Mob q = EntityType.IRON_GOLEM.create(l); q.setNoAi(true); q.setNoGravity(true); q.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); q.moveTo(sea.x + 14, 80, sea.z); l.addFreshEntity(q); return q; }); ticks(5); double[] base = new double[2];
        for (int n : new int[]{0, 1, 10, 100, 500}) on(() -> { Upgrades.set(l, v, Kind.CANNON, n); double d = shot(v, x); if (n == 0) base[0] = d; check("a ball with " + n + " cannon papers", base[0] > 20 && Math.abs(d - Math.min(1024, base[0] * (1 + .05 * n))) < base[0] * .05 + .5, f(d) + " damage, x" + f(d / base[0])); });
        for (int n : new int[]{0, 1, 10, 100, 1000}) on(() -> { Upgrades.set(l, v, Kind.HULL, n); BlockPos p = v.core.offset(1, 0, 2); float full = ShipDurability.hp(l, p); if (n == 0) base[1] = full; boolean held = !ShipDurability.damage(l, p, full * .98f, ShipDurability.Cause.PLAYER) && !l.getBlockState(p).isAir(); ShipDurability.repair(l, p, 1e9f); check("a plank with " + n + " hull papers", held && Math.abs(full / base[1] - 1 - .05 * n) < .001, "bears " + f(full)); });
        on(() -> { BlockPos p = v.core.offset(1, 0, 2); check("and breaks beyond that", ShipDurability.damage(l, p, ShipDurability.hp(l, p) * 1.01f, ShipDurability.Cause.PLAYER), ""); });
        if (Echoes.present()) { on(() -> { x.discard(); Shipyard.dissolve(l, v); }); return; }
        Echoes.standIn = EntityType.WOLF; Wolf w = get(() -> { Wolf q = EntityType.WOLF.create(l); q.setTame(true, true); q.setOwnerUUID(a.getUUID()); Vec3 s = Crew.world(l, v.core.offset(1, 3, 1)); q.moveTo(s.x, s.y - .4, s.z); l.addFreshEntity(q); return q; }); ticks(20); check("signed on", get(() -> { a.setPos(Ships.toWorld(v.sub(l).logicalPose(), Vec3.atBottomCenterOf(v.core.offset(-1, 3, 1)))); return Crews.sign(a, w); }) && get(() -> Crews.hands(v.id).size()) == 1, ""); float hp = w.getMaxHealth(); on(() -> w.setHealth(hp / 2)); double[] hit = new double[1];
        for (int n : new int[]{0, 1, 10, 100, 1000}) { on(() -> Upgrades.set(l, v, Kind.CREW, n)); ticks(25); on(() -> { double k = 1 + .05 * n, want = Math.min(1024, hp * k); x.setHealth(1024); x.invulnerableTime = 0; x.hurt(l.damageSources().mobAttack(w), 4); double blow = 1024 - x.getHealth(); if (n == 0) hit[0] = blow; float before = w.getHealth(); w.invulnerableTime = 0; w.hurt(l.damageSources().generic(), 1); double lost = before - w.getHealth(), whole = want / Math.max(1e-6, lost); w.setHealth(before);
            check("a hand with " + n + " crew papers", Math.abs(w.getMaxHealth() - want) < .1 && Math.abs(before / want - .5) < .03 && Math.abs(blow / hit[0] - k) < .02 * k && Math.abs(whole / (hp * k) - 1) < .05, f(w.getMaxHealth()) + " health, still half of it, blow " + f(blow) + ", falls after " + f(whole) + " wounds of 1"); }); }
        on(() -> Crews.sign(a, w)); ticks(12); check("who signs off is as before", Math.abs(w.getMaxHealth() - hp) < .01 && Math.abs(w.getHealth() - hp / 2) < 1, f(w.getHealth()) + " of " + f(w.getMaxHealth())); on(() -> { w.discard(); x.discard(); Echoes.standIn = null; Shipyard.dissolve(l, v); });
    }

    // ---------------------------------------------------------------- the end of a ship

    private static int[] lying(BlockPos p) {
        int[] n = new int[5]; for (BlockPos q : BlockPos.betweenClosed(p.offset(-14, -10, -14), p.offset(14, 16, 14))) if (l.getBlockEntity(q) instanceof ChestBlockEntity c) { n[4]++; for (int i = 0; i < 27; i++) if (Upgrades.kind(c.getItem(i)) instanceof Kind k) n[k.ordinal()] += c.getItem(i).getCount(); }
        for (ItemEntity e : l.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(20))) if (Upgrades.kind(e.getItem()) instanceof Kind k) n[k.ordinal()] += e.getItem().getCount(); return n;
    }
    private static void lost() throws Exception {
        for (int round = 0; round < 2; round++) {
            boolean chest = round == 0; Vec3 at = sea.add(0, 0, 30 + round * 40); Vessel v = get(() -> boat(a, at)); ticks(30); int[] had = chest ? new int[]{3, 70, 0, 12} : new int[]{100, 5000, 1, 64}; on(() -> { if (chest) l.setBlock(v.core.offset(1, 1, -3), Blocks.CHEST.defaultBlockState(), 3); for (Kind k : Kind.values()) Upgrades.set(l, v, k, had[k.ordinal()]); Flooding.founder(l, v, v.sub(l)); });
            for (int i = 0; i < 300 && get(() -> Fleet.of(l).get(v.id)) != null; i++) ticks(20); BlockPos w = Shipyard.WRECKS.get(v.id); check("she lies on the seabed", w != null, w + ""); if (w == null) continue; ticks(5); int[] n = get(() -> lying(w)); check("her papers lie in " + (chest ? "her chest" : "chests on the wreck"), Arrays.equals(Arrays.copyOf(n, 4), had) && (chest ? n[4] == 1 : n[4] >= 3), Arrays.toString(n) + " (kinds, then chests)");
        }
        Vessel r = get(() -> Shipyard.launch(l, Shipyard.berth(l, sea), Direction.SOUTH, a)); ticks(20); on(() -> { Upgrades.set(l, r, Kind.HULL, 130); a.getInventory().clearContent(); check("a raft taken out of the water hands her papers back", Shipyard.packUp(l, r, a) && a.getInventory().countItem(Kind.HULL.item()) == 130, a.getInventory().countItem(Kind.HULL.item()) + ""); a.getInventory().clearContent(); });
    }

    // ---------------------------------------------------------------- under way

    /** A player as their own game has them: Sable leaves the hulls of a ServerPlayer to that side. In no level. */
    private static class Body extends Player {
        Body(ServerPlayer p, Vec3 at) { super(p.level(), p.blockPosition(), 0, p.getGameProfile()); setPos(at); setInvulnerable(true); }
        @Override public boolean isSpectator() { return false; } @Override public boolean isCreative() { return false; }
    }
    private static Body body; private static Vessel v; private static final List<Mob> COWS = new ArrayList<>(); private static int held, airborne, looks, dead; private static double top, tilt, brake, was; private static String why = ""; private static boolean left; private static long clock;
    private static final int[] SPEEDS = Arrays.stream(System.getProperty("endlessocean.upgradetest.speeds", "0,25,100").split(",")).mapToInt(Integer::parseInt).toArray();
    /** How many papers are let work while the ships sail: as released, unless asked for more. */
    private static final int HOLD = Integer.getInteger("endlessocean.upgradetest.hold", 100); private static double times(int papers) { return 1 + .025 * Math.min(papers, HOLD); }
    /** A hand aboard is a check of its own: one that walks about sets the animals moving, at any speed. */ private static boolean HAND; private static int under; private static double slowest;
    private static Mob hand; private static final int[] ahead = new int[3];
    /** Blocks ahead of her in which the world is loaded and alive, up to 400. */
    private static int road() { double way = Math.hypot(v.motion.vx, v.motion.vz) < .3 ? v.yaw : Math.atan2(v.motion.vx, v.motion.vz); int n = 0; while (n < 400 && l.isPositionEntityTicking(BlockPos.containing(v.at.x + Math.sin(way) * (n + 8), 63, v.at.z + Math.cos(way) * (n + 8)))) n += 8; return n; }
    /** Deep water for a ship's whole way south, the nearest to the place asked for: islands lie closer together than they used to, and one launched on a slope proves nothing. */
    private static Vec3 lane(Vec3 at, int length) {
        return get(() -> { var a = com.raftime.endlessocean.isles.Isles.of(l); for (int k = 0; k < 400; k++) { Vec3 p = at.add((k % 2 == 0 ? 1 : -1) * ((k % 20 + 1) / 2) * 60, 0, k / 20 * 150); boolean deep = true; for (int z = -60; z <= length && deep; z += 20) for (int x = -60; x <= 60 && deep; x += 20) deep = a.ground((int) p.x + x, (int) p.z + z) < 52; if (deep) { if (k > 0) System.out.println("[XTEST] note land in the lane at " + at + ", she sails at " + p); return p; } } throw new IllegalStateException("no deep lane near " + at); });
    }
    private static int struck;
    /** What stands in the water at a place: blocks that reach up to a keel, and the buildings they belong to. */
    private static String around(AABB box) {
        Map<String, Integer> blocks = new TreeMap<>(), builds = new TreeMap<>(); String at = ""; var names = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) continue; var s = l.getBlockState(p); if (s.getCollisionShape(l, p).isEmpty()) continue; blocks.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), 1, Integer::sum); if (at.isEmpty()) at = p.toShortString();
            for (var e : l.structureManager().getAllStructuresAt(p).keySet()) builds.merge(names.getKey(e) + "", 1, Integer::sum);
        }
        return blocks + (at.isEmpty() ? "" : " from " + at) + ", buildings there " + builds.keySet() + ", creatures " + l.getEntities((Entity) null, box, e -> !COWS.contains(e) && e != a && e != mate && e != hand).stream().map(e -> e.getType().toShortString()).distinct().toList();
    }
    private static boolean gone() { return v.sub(l) == null; }
    private static Vec3 local(Entity e) { return gone() ? new Vec3(999, 999, 999) : Ships.toLocal(v.sub(l).logicalPose(), e.position()).subtract(Vec3.atLowerCornerOf(v.core)); }
    private static Vec3 deck(double x, double z) { if (gone()) throw new IllegalStateException("the ship is gone: in the fleet " + (Fleet.of(l).get(v.id) == v) + ", sinking " + v.sinking + ", water " + f(v.water) + ", last at " + v.at); return Ships.toWorld(v.sub(l).logicalPose(), Vec3.atLowerCornerOf(v.core).add(x, 3.05, z)); }
    /** A light hull under two grand sails: about ten blocks a second without papers, close to the most a ship can do. */
    private static void sail(Vec3 at, int papers) throws Exception {
        at(at); settle(); v = get(() -> boat(a, at)); struck = 0; ticks(5);
        on(() -> { mast(Reg.GRAND_SAIL.get(), 3); mast(Reg.GRAND_SAIL.get(), -2); int z = -7; while (l.getBlockState(v.core.offset(0, 0, z)).isAir()) z++; l.setBlock(v.core.offset(0, 0, z - 1), Reg.RUDDER.get().defaultBlockState().setValue(RudderBlock.FACING, Direction.SOUTH), 3); Upgrades.set(l, v, Kind.SPEED, papers); for (int i = 0; i < 4; i++) for (int turn = 0; turn < 20; turn++) {
                Mob c = EntityType.COW.create(l); c.goalSelector.removeAllGoals(q -> true); Vec3 w = deck(i % 2 == 0 ? -1.5 : 2.5, i < 2 ? -3 : 2.5); c.moveTo(w.x, w.y, w.z); c.setPersistenceRequired();
                // the pack lets some never into the world; such a one stands in the air for ever and looks as if the ship had lost it
                if (l.addFreshEntity(c) && l.getEntity(c.getUUID()) == c) { COWS.add(c); break; } System.out.println("[XTEST] note cow " + i + " was not let into the world, another one is asked for"); c.discard(); for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(w, w).inflate(1.2), m -> !COWS.contains(m) && m != hand)) m.discard(); /* what the pack put there instead */
            } body = new Body(a, deck(2.3, -.5)); left = false;
            if (HAND) { Echoes.standIn = EntityType.WOLF; Wolf wolf = EntityType.WOLF.create(l); hand = wolf; wolf.setTame(true, true); wolf.setOwnerUUID(a.getUUID()); Vec3 w = deck(-.5, 1.5); hand.moveTo(w.x, w.y, w.z); l.addFreshEntity(hand); var team = l.getScoreboard().getPlayerTeam("hands"); if (team == null) team = l.getScoreboard().addPlayerTeam("hands"); team.setCollisionRule(net.minecraft.world.scores.Team.CollisionRule.NEVER); l.getScoreboard().addPlayerToTeam(hand.getScoreboardName(), team); /* so that it does not push the cows about */ } });
        ticks(20); if (hand != null) on(() -> { a.setPos(deck(-.5, 0)); if (!Crews.sign(a, hand)) System.out.println("[XTEST] note no crew signed on"); });
        each = () -> {
            if (v.sub(l) == null) return; if (v.struckTimes > struck) { struck = v.struckTimes; var b = v.sub(l).boundingBox(); System.out.println("[XTEST] note struck, " + struck + " times now, at " + v.at + ": " + around(new AABB(b.minX() - 1.5, b.minY() - 1.5, b.minZ() - 1.5, b.maxX() + 1.5, b.minY() + 5, b.maxZ() + 1.5))); } if (l.getGameTime() % 10 == 0) for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(v.at, v.at).inflate(70), m -> m != hand && !COWS.contains(m) && m.getType().toShortString().contains("serpent"))) { System.out.println("[XTEST] note a " + m.getType().toShortString() + " is sent away"); m.discard(); } ShipSpots.put(a, v.sub(l), Vec3.atLowerCornerOf(v.core).add(.5, 3, -4.5)); l.getChunkSource().move(a); body.baseTick(); body.travel(Vec3.ZERO); looks++; if (looks > 1) slowest = Math.min(slowest, v.speed()); if (v.soft < v.own - .01 && v.shore > 1e8 && v.steady >= v.own) under++; if (looks % 10 == 0) { int r = road(); ahead[0] = Math.min(ahead[0], r); ahead[1] += r; ahead[2]++; } if (v.edge < 1 || v.soft < v.motion.top() - .5) held++; /* the pace she keeps in new sea always has a value; it only holds her back where it is below what she could do */ if (((EntityMovementExtension) body).sable$getTrackingSubLevel() != v.sub(l)) airborne++;
            for (Mob c : COWS) if (!l.isPositionEntityTicking(c.blockPosition())) { dead++; break; } for (Mob c : COWS) if (!left && c.position().distanceTo(v.at) > 14) { left = true; System.out.println("[XTEST] note a cow is left behind: she does " + f(v.speed()) + ", free " + f(v.free) + ", allowed " + f(v.edge) + ", cow ticks " + l.isPositionEntityTicking(c.blockPosition()) + " age " + c.tickCount + " on her " + (Ships.under(c) == v.sub(l)) + " at " + c.position() + ", ship " + v.at); } double s = Math.hypot(v.motion.vx, v.motion.vz); top = Math.max(top, v.speed()); lane(); if ((was - s) * 20 > jolt) { jolt = (was - s) * 20; joltAt = f(was) + " to " + f(s) + ", allowed " + f(v.edge) + (v.edge <= 0 ? ", not awake: " + corners() : ""); } if ((was - s) * 20 > brake && was > v.own + 1.5) { brake = (was - s) * 20; why = f(was) + " to " + f(s) + " in a tick with " + f(v.free) + " blocks free, allowed " + f(v.edge) + ", sea allows " + f(v.motion.ceiling) + (v.free <= 0 ? ", gap: " + ShipPhysics.gap : "") + (v.edge <= 0 ? ", corners of the box around her that are not awake: " + corners() : ""); } was = s; tilt = Math.max(tilt, Math.toDegrees(v.motion.tilt));
        };
        // the pack's Shiny also takes one away after it has come: it never lived a tick, and would hang in the air behind the ship
        ticks(10); on(() -> { for (int i = 0; i < COWS.size(); i++) { Mob c = COWS.get(i); if (!c.isRemoved() && c.tickCount > 0) continue; System.out.println("[XTEST] note cow " + i + " never lived (removed " + c.isRemoved() + ", age " + c.tickCount + "), another one takes its place; about here " + l.getEntitiesOfClass(Mob.class, new AABB(c.position(), c.position()).inflate(3), m -> m != c).stream().map(m -> m.getType().toShortString()).toList());
            Vec3 w = deck(i % 2 == 0 ? -1.5 : 2.5, i < 2 ? -3 : 2.5); c.discard(); for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(w, w).inflate(1.2), m -> !COWS.contains(m) && m != hand)) m.discard();
            for (int k = 0; k < 8; k++) { Mob n = EntityType.COW.create(l); n.goalSelector.removeAllGoals(q -> true); n.moveTo(w.x, w.y, w.z); n.setPersistenceRequired(); if (l.addFreshEntity(n) && l.getEntity(n.getUUID()) == n) { COWS.set(i, n); break; } n.discard(); } } });
        ticks(60); List<Vec3> aboard = places(); check("everybody is on her deck before she sails", aboard.stream().allMatch(p -> p.y > 2 && Math.abs(p.x) < 5 && Math.abs(p.z) < 9), aboard + "");
    }
    private static void mast(SailBlock b, int z) { for (int i = 0; i < b.size.height; i++) l.setBlock(v.core.offset(0, 3 + i, z), b.defaultBlockState().setValue(SailBlock.FACING, Direction.SOUTH).setValue(SailBlock.PART, i), 3); }
    private static List<Vec3> places() { return get(() -> { List<Vec3> o = new ArrayList<>(); for (Mob c : COWS) o.add(local(c)); o.add(local(body)); return o; }); }
    private static String who = "";
    private static double moved(List<Vec3> from) { double m = 0; List<Vec3> now = places(); StringBuilder b = new StringBuilder(); for (int i = 0; i < from.size(); i++) { double d = now.get(i).distanceTo(from.get(i)); m = Math.max(m, d); if (d > .3 && i < COWS.size()) { Mob c = COWS.get(i); b.append(get(() -> " [doing " + c.goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).map(g -> g.getGoal().getClass().getSimpleName()).toList() + " of " + c.goalSelector.getAvailableGoals().size() + ", way " + (c.getNavigation().isInProgress()) + ", near " + l.getEntities(c, c.getBoundingBox().inflate(1.5)).stream().map(e -> e.getType().toShortString()).toList() + "]")); } if (d > .3) b.append(i < COWS.size() ? " cow " + i : " player").append(" from ").append(from.get(i)).append(" to ").append(now.get(i)); } if (hand != null) b.append(" hand at ").append(get(() -> local(hand))); who = m > .3 ? " (" + b.toString().trim() + ")" : ""; return m; }
    private static void fresh() { on(() -> { held = airborne = looks = dead = under = 0; slowest = 1e9; joltAt = ""; top = tilt = brake = jolt = 0; ahead[0] = 999; ahead[1] = ahead[2] = 0; why = ""; was = Math.hypot(v.motion.vx, v.motion.vz); clock = System.nanoTime(); }); }
    private static String state() { return (who.isEmpty() ? "" : "who moved:" + who + ", ") + "top " + f(top) + " blocks a second, lean " + f(tilt) + ", eased off in " + held + " of " + looks + " ticks (hardest " + f(brake) + " a second" + (brake > 8 ? ": " + why : "") + "), slowest " + f(slowest) + ", over ground that stands still in " + dead + ", player off the deck in " + airborne + ", " + f(looks * 1e9 / (System.nanoTime() - clock)) + " ticks a second"; }
    private static void away() { each = null; on(() -> { for (Mob c : COWS) c.discard(); COWS.clear(); if (hand != null) { hand.discard(); Echoes.standIn = null; } hand = null; if (v.sub(l) != null) Shipyard.dissolve(l, v); }); }
    private static void storm(boolean on) { on(() -> { SeaData d = SeaData.get(srv); if (on) { EOConfig.STORM_DAMAGE.set(0.0); Weather.begin(d, l.random); d.stormHeight = 8; d.rogueAt = -1; d.activeTicks += EOConfig.STORM_RAMP.get() * 20L; d.stormPeak = 40000; } else { Weather.end(d, l.random); d.nextStorm = Long.MAX_VALUE / 2; EOConfig.STORM_DAMAGE.set(1.0); } WaveState w = Ocean.of(l).state.copy(); w.storm = on ? .9 : 0; w.waveHeight = on ? 8 : .4; w.rogueActive = false; Ocean.of(l).state = w; }); }

    /** Looks at a place of the world where a ship touched something: -Dendlessocean.upgradetest.look=x,z. */
    private static void look() throws Exception {
        String w = System.getProperty("endlessocean.upgradetest.look", ""); if (w.isEmpty()) return; int[] c = Arrays.stream(w.split(",")).mapToInt(Integer::parseInt).toArray();
        for (int i = 0; i + 1 < c.length; i += 2) { int x = c[i], z = c[i + 1]; at(new Vec3(x, 63, z)); settle(); note("at " + x + " " + z + ", 54 to 70 high: " + get(() -> around(new AABB(x - 40, 54, z - 40, x + 40, 70, z + 40)))); }
    }
    private static void manned() throws Exception {
        HAND = true; try { for (boolean way : new boolean[]{false, true}) {
            Crews.giveWay = way; sail(lane(sea.add(-650, 0, 0), 900), 25); on(() -> ClientDemo.sails(l, v, true)); ticks(160); List<Vec3> p = places(); fresh(); ticks(600); double off = moved(p);
            if (!way) { note("as it was, a hand that walks about moved the animals " + f(off) + who); away(); continue; }
            check("a hand signed on stays aboard with 25 speed papers", hand != null && hand.isAlive() && hand.position().distanceTo(v.at) < 14, state()); check("and moves nobody out of their place", off < .6, "animals moved " + f(off) + ", " + state());
            check("a hand and a cow that meet: only the hand steps aside", get(() -> { Mob c = COWS.get(0); Vec3 d = c.position(); hand.setPos(d.x + .3, d.y, d.z); c.setDeltaMovement(Vec3.ZERO); hand.setDeltaMovement(Vec3.ZERO); ((EntityMovementExtension) hand).sable$setTrackingSubLevel(v.sub(l)); hand.push(c); c.push(hand); return c.getDeltaMovement().horizontalDistance() < 1e-6 && hand.getDeltaMovement().horizontalDistance() > .01; }), ""); away();
        } } finally { HAND = false; Crews.giveWay = true; }
    }
    /**
     * -Dendlessocean.upgradetest.only=anchor: a light ship as fast as any, without papers and with 100, once with her winch forward and once right aft. People, cows and a thing that lies loose stay on deck while the
     * anchor brings her round and while it stops her; it takes hold at once, lets go at once, and can be let go again at once.
     */
    private static void anchor() throws Exception {
        for (int n : new int[]{0, 100}) for (boolean aft : new boolean[]{false, true}) {
            String name = " with " + n + " papers, winch " + (aft ? "aft" : "forward"); sail(lane(sea.add((n == 0 ? -400 : 400) + (aft ? 150 : 0), 0, 0), 900), n); BlockPos w = v.core.offset(aft ? 0 : -3, 3, aft ? -6 : 2);
            ItemEntity loose = get(() -> { l.setBlock(w, Reg.ANCHOR_WINCH.get().defaultBlockState().setValue(AnchorWinchBlock.FACING, aft ? Direction.NORTH : Direction.WEST), 3); Vec3 d = deck(-.5, -1.5); ItemEntity i = new ItemEntity(l, d.x, d.y + .1, d.z, new ItemStack(Items.DIAMOND), 0, 0, 0); i.setNeverPickUp(); i.setUnlimitedLifetime(); l.addFreshEntity(i); return i; });
            on(() -> ClientDemo.sails(l, v, true)); ticks(160 + n * 3); int blocks = get(() -> Ships.profile(v.sub(l)).blocks); double fast = v.speed(); List<Vec3> p = places(); Vec3 lay = get(() -> local(loose)); fresh();
            on(() -> ShipControl.toggleAnchor(l, v, w)); double yaw = v.yaw, turned = 0, pull = 0, quarter = -1; int bit = -1; Vec3 iron = new Vec3(v.ironX, 0, v.ironZ); double first = v.cable;
            for (int i = 0; i < 100; i++) { ticks(2); if (bit < 0 && v.motion.tension > 0) bit = i * 2 + 2; pull = Math.max(pull, v.motion.tension / Math.max(1, get(() -> v.sub(l).getMassTracker().getMass()))); turned += ShipPhysics.wrap(v.yaw - yaw); yaw = v.yaw; if (quarter < 0 && Math.abs(turned) > Math.PI / 2) quarter = (i + 1) / 10.; }
            double off = moved(p), rolled = get(() -> local(loose)).distanceTo(lay), slid = Math.hypot(v.ironX - iron.x, v.ironZ - iron.z); boolean free = held == 0; String s = "from " + f(fast) + " blocks a second, first pull after " + bit + " ticks, hardest " + f(pull) + " a second squared, " + f(Math.toDegrees(Math.abs(turned))) + " degrees in ten seconds, a quarter after " + f(quarter) + " s, cable " + f(first) + " to " + f(v.cable) + ", iron moved " + f(slid);
            check("the anchor takes hold at once and brings her round" + name, bit > 0 && bit <= 10 && Math.abs(turned) > Math.PI / 2 && slid < 1, s); check("and everybody and everything stays aboard" + name, off < 1.2 && rolled < 1.5 && airborne < 20, "moved " + f(off) + ", the loose diamond " + f(rolled) + ", " + state());
            check("nothing of her breaks" + name, get(() -> Ships.profile(v.sub(l)).blocks) == blocks && v.holes.isEmpty() && v.struckTimes == struck, get(() -> Ships.profile(v.sub(l)).blocks) + " of " + blocks + " blocks, struck " + v.struckTimes);
            double spin = v.motion.wy, way = v.speed(); on(() -> ShipControl.toggleAnchor(l, v, w)); ticks(2); check("raised, it lets go with the key press and she keeps her way" + name, !v.holding && v.motion.tension == 0 && v.speed() > way * .9, "pull " + f(v.motion.tension) + ", " + f(way) + " then " + f(v.speed()) + " blocks a second, spin " + f(Math.toDegrees(spin)) + " then " + f(Math.toDegrees(v.motion.wy)));
            ticks(4); on(() -> ShipControl.toggleAnchor(l, v, w)); int again = -1, holds = -1; double turning = v.motion.wy; for (int i = 1; i <= 40 && again < 0; i++) { ticks(1); if (holds < 0 && v.holding) holds = i; if (v.motion.tension > 0 || v.holding && v.speed() < 1) again = i; }
            // a ship that still swings toward the iron has to pass it before a chain can pull: 16 ticks for this one where the sea ahead holds her back, by tools/ships/anchor.sh again
            check("and it can be let go again straight away" + name, holds > 0 && holds <= 8 && again > 0 && again <= 24, "holds after " + holds + " ticks, pulls after " + again + ", from " + f(Math.toDegrees(turning)) + " degrees and " + f(v.speed()) + " blocks a second"); on(() -> ShipControl.toggleAnchor(l, v, w)); ticks(100); p = places(); Vec3 lay2 = get(() -> local(loose)); fresh();
            double was = v.speed(); Vec3 at = v.at; on(() -> { ClientDemo.sails(l, v, false); ShipControl.toggleAnchor(l, v, w); }); int rest = -1; for (int i = 0; i < 80; i++) { ticks(2); if (Math.hypot(v.motion.vx, v.motion.vz) > .6) rest = -1; else if (rest < 0) rest = i * 2 + 2; } double ran = v.at.subtract(at).horizontalDistance(); Vec3 lies = v.at; off = moved(p); rolled = get(() -> local(loose)).distanceTo(lay2);
            check("with sails furled it stops her within six seconds" + name, rest > 0 && rest <= 120, "from " + f(was) + " after " + f(rest / 20.) + " s and " + f(ran) + " blocks, moved " + f(off) + ", the loose diamond " + f(rolled) + ", " + state()); check("and nobody goes over the bow" + name, off < 1.2 && rolled < 1.5, "");
            ticks(600); check("there she lies" + name, v.at.subtract(lies).horizontalDistance() < 1.5, f(v.at.subtract(lies).horizontalDistance()) + " blocks in half a minute"); on(loose::discard); away();
        }
    }
    private static void sailing() throws Exception {
        double base = 0; for (int n : SPEEDS) { int row = List.of(0, 25, 50, 75, 100).indexOf(n);
            // each her own strip of new sea, so that none of it is there yet
            sail(lane(sea.add((row - 1.5) * 260, 0, 0), 900), n); on(() -> ClientDemo.sails(l, v, true)); ticks(60 + n * 4); fresh(); List<Vec3> p = places(); Vec3 from = v.at; ticks(400); double way = v.at.subtract(from).horizontalDistance() / 20, speed = top, k = times(n); if (n == 0 || base == 0) base = n == 0 ? speed : 9.35; int[] road = {ahead[0], ahead[1] / Math.max(1, ahead[2])}; double off = moved(p);
            check("people and cows stay aboard with " + n + " speed papers", off < 1.2 && airborne < 40 && under == 0, "asked below her own speed in " + under + " ticks, " + "moved " + f(off) + ", " + state()); if (!there) note("her speed with " + n + " could not be measured, the sea was not there"); else if (road[1] < 24 || HOLD > 25 && n > 25) note("her speed with " + n + " could not be measured: only " + road[1] + " blocks of sea ahead on average, top " + f(speed) + ", " + f(way) + " blocks a second"); else check("she reaches her speed with " + n, speed > base * k * (held > 40 ? .6 : .93) && speed < base * k * 1.05, f(speed) + ", x" + f(speed / base) + " of x" + f(k) + "; over 20 seconds " + f(way) + " on average, " + f(100 * way / (base * k)) + "% of it; loaded ahead " + road[1] + " blocks on average, " + road[0] + " at least; crew aboard " + (hand != null && hand.isAlive() && hand.position().distanceTo(v.at) < 14)); check("and never brakes hard before the edge with " + n, brake < 14, f(brake) + " blocks a second lost every second at worst: " + why);
            p = places(); fresh(); double yaw = v.yaw, turned = 0; on(() -> { BlockPos w = v.core.offset(0, 3, -6); l.setBlock(w, Reg.WHEEL.get().defaultBlockState(), 3); ShipControl.operate(a, w); ShipControl.station(a).right = true; }); for (int i = 0; i < 100; i++) { ticks(2); turned += Math.abs(ShipPhysics.wrap(v.yaw - yaw)); yaw = v.yaw; } double blade = v.rudder; on(() -> ShipControl.leave(a)); double q = moved(p); check("hard over with " + n, Math.toDegrees(turned) > (held > 40 ? 45 : 90) && q < 1.5 && tilt < 25, f(Math.toDegrees(turned)) + " degrees in ten seconds, rudder at " + f(blade) + ", blade " + (get(() -> v.rudders.stream().anyMatch(q2 -> ShipControl.rudderWet(l, q2))) ? "wet" : "dry") + ", people and cows moved " + f(q) + ", " + state());
            if (n == 100) {
                ticks(100); p = places(); on(() -> body.setDeltaMovement(body.getDeltaMovement().add(0, .42, 0))); ticks(25); double j = moved(p); check("a jump at that speed ends where it began", j < 1, f(j));
                storm(true); ticks(160); p = places(); fresh(); ticks(400); q = moved(p); check("through a storm of eight blocks with 100", q < 4 && v.sub(l) != null && !v.sinking && tilt < 35 && top < 14, "people and cows moved " + f(q) + ", " + state()); storm(false); ticks(300);
                p = places(); double at = v.speed(); on(() -> Upgrades.set(l, v, Kind.SPEED, 0)); fresh(); ticks(10); double soon = v.speed(); ticks(300); q = moved(p); check("papers taken out slow her gently", soon > at * .8 - (held > 0 ? 4 : 0) && v.speed() < base * 1.1 && brake < 14 && q < 1.5, f(at) + ", " + f(soon) + " after half a second, " + f(v.speed()) + " after fifteen, moved " + f(q) + ", " + state());
            }
            away();
        }
    }
    private static final TicketType<ChunkPos> READY = TicketType.create("upgrade_test_sea", Comparator.comparingLong(ChunkPos::toLong));
    /**
     * Speed alone, apart from how fast the machine makes new sea: a lane of sea is made first, she sails it from end to end, runs on into sea that is not there, waits there with everybody aboard,
     * and says how many chunks a second this machine makes. Asked for by name only.
     */
    private static void calm() throws Exception {
        for (int n : SPEEDS) {
            Vec3 at = lane(sea.add((List.of(0, 25, 50, 75, 100).indexOf(n) - 1.5) * 260, 0, 0), 1300); at(at); settle(); double k = times(n), pace = 9.35 * k; int rows = (int) (pace * 32 + 250) / 16, cx = (int) at.x >> 4, cz = (int) at.z >> 4; long t0 = System.nanoTime(); int made = 0;
            for (int z = -3; z < rows; z += 4) { int q = z; on(() -> { for (int x = -4; x <= 4; x++) for (int i = 0; i < 4; i++) { ChunkPos c = new ChunkPos(cx + x, cz + q + i); l.getChunkSource().addRegionTicket(READY, c, 0, c); } });
                while (!get(() -> { for (int x = -4; x <= 4; x++) for (int i = 0; i < 4; i++) if (l.getChunkSource().getChunkNow(cx + x, cz + q + i) == null) return false; return true; })) { Thread.sleep(200); if (System.nanoTime() - t0 > 780e9) break; } made += 36; if (System.nanoTime() - t0 > 780e9) break; }
            double took = (System.nanoTime() - t0) / 1e9; note(made + " chunks of sea in " + f(took) + " s: " + f(made / took) + " a second");
            sail(at, n); on(() -> ClientDemo.sails(l, v, true)); ticks(240); fresh(); List<Vec3> p = places(); Vec3 from = v.at; ticks(300); double way = v.at.subtract(from).horizontalDistance() / 15, off = moved(p); int free = held;
            check("calm at " + n + " where the sea is there", off < .5 && airborne < 5 && brake < 8 && free < 15 && way > pace * .97 && tilt < 15, "moved " + f(off) + ", " + f(way) + " blocks a second on average of " + f(pace) + ", loaded ahead " + ahead[1] / Math.max(1, ahead[2]) + " on average, " + ahead[0] + " at least; crew aboard " + (hand != null && hand.isAlive() && hand.position().distanceTo(v.at) < 14) + ", " + state());
            fresh(); Vec3 end = v.at; ticks(700); off = moved(p); check("at " + n + " she stops softly where the sea ends and waits with everybody aboard", off < 1 && brake < 20 && airborne < 5, "went on " + f(v.at.subtract(end).horizontalDistance()) + ", now " + f(v.speed()) + ", moved " + f(off) + ", crew aboard " + (hand != null && hand.isAlive() && hand.position().distanceTo(v.at) < 14) + ", " + state()); away();
            on(() -> { for (int z = -3; z < rows + 4; z++) for (int x = -4; x <= 4; x++) { ChunkPos c = new ChunkPos(cx + x, cz + z); l.getChunkSource().removeRegionTicket(READY, c, 0, c); } });
        }
    }
    /** Only makes sea, lane after lane, the way "calm" does, and watches: why does it come at eight chunks a second on one day and at half a chunk on another? */
    private static void newsea() throws Exception {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(SeaWatch.class); long all = System.nanoTime(); int first = Integer.getInteger("endlessocean.upgradetest.first", 1);
        for (int r = 0; r < 6 && System.nanoTime() - all < 900e9; r++) {
            Vec3 at = lane(sea.add(((first + r) % 6 - 1.5) * 260, 0, r / 6 * 1600), 1300); if (r % 2 == 1) for (int h = 0; h < 6; h++) { at(at.add(1200 + h * 700, 0, 900)); ticks(25 + 10 * h); } at(at); settle(); int rows = 72, cx = (int) at.x >> 4, cz = (int) at.z >> 4, made = 0; long t0 = System.nanoTime(); boolean looked = false; StringBuilder b = new StringBuilder(); note("lane " + r + " at " + at); int before = Unloads.waited; double worst = 0;
            try (SeaWatch w = new SeaWatch(l)) { for (int z = -3; z < rows && System.nanoTime() - t0 < 400e9; z += 4) { int q = z; long t1 = System.nanoTime(); on(() -> { for (int x = -4; x <= 4; x++) for (int i = 0; i < 4; i++) { ChunkPos c = new ChunkPos(cx + x, cz + q + i); l.getChunkSource().addRegionTicket(READY, c, 0, c); } });
                while (!get(() -> { for (int x = -4; x <= 4; x++) for (int i = 0; i < 4; i++) if (l.getChunkSource().getChunkNow(cx + x, cz + q + i) == null) return false; return true; })) { Thread.sleep(200); if (!looked && System.nanoTime() - t1 > 12e9) { looked = true; look(new Vec3(at.x, 63, (cz + q + 1) * 16 + 8), "a row that waits, lane " + r); } if (System.nanoTime() - t0 > 400e9) break; }
                made += 36; worst = Math.max(worst, (System.nanoTime() - t1) / 1e9); b.append(f((System.nanoTime() - t1) / 1e9)).append(' '); } }
            double took = (System.nanoTime() - t0) / 1e9; note("lane " + r + ": " + made + " chunks of sea in " + f(took) + " s: " + f(made / took) + " a second" + (r % 2 == 1 ? ", after six hops" : "") + ", unloads left for the next tick " + (Unloads.waited - before) + "; seconds for each four rows: " + b);
            check("new sea never stands still, lane " + r, worst < 15, "four rows took " + f(worst) + " s at most");
            on(() -> { for (int z = -3; z < rows + 4; z++) for (int x = -4; x <= 4; x++) { ChunkPos c = new ChunkPos(cx + x, cz + z); l.getChunkSource().removeRegionTicket(READY, c, 0, c); } });
        }
    }
    /** The hardest slowing at any speed, also below her own, where every ship brakes as ordinary ships do. */ private static double jolt; private static String joltAt = "";
    private static final ArrayDeque<String> LAST = new ArrayDeque<>(); private static double beam, freeWas; private static int gone; private static boolean watch; private static long tickAt;
    /** Living sea that ends all at once right ahead of her: which side of her lane is asleep, how far she has drifted, and whether the server had just stumbled. */
    private static void lane() {
        long t = System.nanoTime(), took = (t - tickAt) / 1000000; tickAt = t; if (!watch || v.sub(l) == null) { LAST.clear(); return; }
        double free = v.edge <= 0 ? 0 : v.free, lost = freeWas - free; freeWas = free; LAST.addLast(f(v.speed()) + "/" + f(v.free) + "/" + f(v.edge) + "/" + f(v.lead) + "/" + took + "ms/" + f(v.at.x) + "/" + f(Math.toDegrees(v.yaw))); if (LAST.size() > 25) LAST.removeFirst();
        if (lost < 8 && !(v.edge <= 0 && v.speed() > 5) || v.speed() < 5 || v.shore < 1e8) return; if (gone++ > 3) return;
        double way = Math.atan2(v.motion.vx, v.motion.vz), ux = Math.sin(way), uz = Math.cos(way); StringBuilder b = new StringBuilder(); for (int i = -2; i <= 2; i++) { b.append(i == -2 ? "" : " | "); double o = i * (beam + 1) / 2; for (int d = -8; d <= 40; d += 8) b.append(l.isPositionEntityTicking(BlockPos.containing(v.at.x + ux * d + uz * o, 63, v.at.z + uz * d - ux * o)) ? 'T' : l.getChunkSource().getChunkNow(Mth(v.at.x + ux * d + uz * o), Mth(v.at.z + uz * d - ux * o)) != null ? 'F' : '.'); }
        StringBuilder why = new StringBuilder(); int told = 0; Object dist = null; try { dist = field(l.getChunkSource(), "distanceManager"); var m = DistanceManager.class.getDeclaredMethod("getTicketDebugString", long.class); m.setAccessible(true); Set<Long> seen = new HashSet<>();
            for (int d = -8; d <= 24 && told < 4; d += 4) for (int i = -1; i <= 1; i++) { BlockPos q = BlockPos.containing(v.at.x + ux * d + uz * i * (beam + 1), 63, v.at.z + uz * d - ux * i * (beam + 1)); ChunkPos c = new ChunkPos(q); if (l.isPositionEntityTicking(q) || !seen.add(c.toLong())) continue; if (told++ == 4) break; why.append("\n[XTEST] tree   asleep ").append(c).append(' ').append(l.getChunkSource().getChunkDebugData(c).replace('\n', ' ')).append("; tickets ").append(m.invoke(dist, c.toLong())); }
        } catch (Exception x) { why.append(x); }
        System.out.println("[XTEST] note the ticks before: speed/free/allowed/lead/ms/x/heading " + LAST + why);
        System.out.println("[XTEST] note living sea ahead fell from " + f(free + lost) + " to " + f(free) + " at " + f(v.speed()) + ", x " + f(v.at.x) + ", her lane from " + f(v.at.x - beam - 1) + " to " + f(v.at.x + beam + 1) + ", course " + f(Math.toDegrees(way)) + ", tick took " + took + " ms, papers count " + f(v.motion.quick) + ", lead " + f(v.lead) + ", from one side to the other, 8 behind to 40 ahead: " + b);
    }
    private static int Mth(double x) { return (int) Math.floor(x) >> 4; }
    private static String corners() { StringBuilder o = new StringBuilder(); if (v.sub(l) == null) return "she is gone"; var b = v.sub(l).boundingBox(); for (double x : new double[]{b.minX(), (b.minX() + b.maxX()) / 2, b.maxX()}) for (double z : new double[]{b.minZ(), (b.minZ() + b.maxZ()) / 2, b.maxZ()}) if (!l.isPositionEntityTicking(BlockPos.containing(x, 63, z))) o.append((int) x).append(' ').append((int) z).append("; "); return o.isEmpty() ? "none" : o.toString(); }
    /** All papers out at full speed in new sea, in turn with and without the change of rules waiting for her own speed, each pair in the same place across the chunks. */
    private static void taken() throws Exception {
        Map<Boolean, List<Double>> worst = new TreeMap<>(), any = new TreeMap<>(); Map<Boolean, Integer> ends = new TreeMap<>(); long t0 = System.nanoTime(); int first = Integer.getInteger("endlessocean.upgradetest.first", 0);
        try { for (int k = 0; k < 24 && System.nanoTime() - t0 < 1000e9; k++) {
            boolean even = k % 2 == 1; ShipPhysics.fades = even; Vec3 at = lane(sea.add(-3600 + k % 9 * 900, 0, 1200 + k / 9 * 1600), 900);
            at = new Vec3(Math.floor(at.x / 16) * 16 + new double[]{3, 11.5, 2, 12.5, 4}[(k / 2 + first) % 5], at.y, at.z); at(at); make(at, 4); sail(at, 100); beam = get(() -> { var b = v.sub(l).getPlot().getBoundingBox(); return (b.maxX() - b.minX() + 1) / 2.0; }); freeWas = 0; gone = 0; watch = true; on(() -> ClientDemo.sails(l, v, true)); for (int i = 0; i < 40 && v.shore > 60; i++) ticks(10);
            List<Vec3> p = places(); double from = v.speed(); on(() -> Upgrades.set(l, v, Kind.SPEED, 0)); fresh(); for (int i = 0; i < 40 && v.shore > 60; i++) ticks(10); watch = false; double off = moved(p); boolean land = v.shore <= 60 || v.struckTimes > 0;
            note((even ? "repaired" : "as it was") + ", living sea lost at once " + gone + " times, papers out at " + f(from) + ", " + f(v.speed()) + " after twenty seconds, hardest " + f(brake) + (land ? ", land in her way, does not count" : "") + ", moved " + f(off) + ": " + why + "; at any speed " + f(jolt) + ": " + joltAt); if (!land && from > 14) { worst.computeIfAbsent(even, q -> new ArrayList<>()).add(brake); any.computeIfAbsent(even, q -> new ArrayList<>()).add(jolt); }
            ends.merge(even, gone, Integer::sum); if (even && !land) check("papers taken out slow her gently, " + k, brake < 14 && off < 1, f(brake) + ", moved " + f(off)); away();
        } } finally { ShipPhysics.fades = true; }
        note("living sea that ended at once, as it was and repaired: " + ends + "; hardest slowing " + worst + "; at any speed " + any); check("measured both ways", worst.size() == 2, "");
    }
    private static java.nio.file.Path marks() { return srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("upgradetest-marks.txt"); }
    private static final List<BlockPos> MARKS = new ArrayList<>();
    /** A block of gold high over the sea, in a chunk that is there: whatever becomes of the chunk, it has to be there again. */
    private static void mark(double x, double z) { on(() -> { BlockPos p = BlockPos.containing(x, 120 + MARKS.size() % 40, z); if (l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) return; l.setBlock(p, Blocks.GOLD_BLOCK.defaultBlockState(), 3); MARKS.add(p); }); }
    private static int size(String n) { Object o = SeaWatch.field(l.getChunkSource().chunkMap, n); return o instanceof Map<?, ?> m ? m.size() : o instanceof Collection<?> c ? c.size() : -1; }
    private static void hop(double x, double z) { on(() -> { for (ServerPlayer q : List.of(a, mate)) { q.teleportTo(l, x, 85, z, 0, 0); l.getChunkSource().move(q); } }); }
    /**
     * Six minutes at 32 blocks a second, with turns back into sea that has just been let go: edits in chunks that are unloaded at that moment are kept, and neither chunks nor memory pile up.
     * The last edits are made just before the server stops; the second start looks for all of them.
     */
    private static void voyage() throws Exception {
        double x = sea.x, z = sea.z + 3000; List<Integer> held = new ArrayList<>(), heap = new ArrayList<>(); int before = Unloads.waited, lost = 0, most = 0, long0 = 0, longest = 0; long sum = 0; Random r = new Random(7);
        for (int step = 0; step < 720; step++) {
            z += 16; hop(x, z); ticks(10); if (step % 6 == 0) mark(x + r.nextInt(64) - 32, z - r.nextInt(96));
            int wait = get(() -> size("pendingUnloads")); most = Math.max(most, wait); sum += wait; long0 = wait > 300 ? long0 + 1 : 0; longest = Math.max(longest, long0);
            if (step % 25 == 24) { mark(x, z); mark(x + 8, z + 24); hop(x + 900, z); ticks(1 + r.nextInt(120)); hop(x, z); ticks(1 + r.nextInt(60)); } // away and back while they are let go
            if (step % 90 == 89) { int n = get(() -> size("updatingChunkMap")); System.gc(); int mb = (int) ((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20); held.add(n); heap.add(mb); note("after " + (step + 1) * 16 + " blocks: " + n + " chunks held, " + get(() -> size("pendingUnloads") + " unloads pending, " + size("unloadQueue") + " in the queue, " + size("toDrop") + " to drop") + ", " + mb + " MB, left for the next tick so far " + (Unloads.waited - before) + ", " + MARKS.size() + " marks, ms a tick " + f(srv.getAverageTickTimeNanos() / 1e6)); }
        }
        note("chunks waiting to be unloaded, looked at twice a second: " + sum / 720 + " on average, " + most + " at most, more than 300 for " + f(longest / 2.) + " s at a stretch at most");
        hop(sea.x - 3000, sea.z); int gone = 0; for (int i = 0; i < 120 && (gone = get(() -> (int) MARKS.stream().filter(p -> l.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null).count())) < MARKS.size(); i++) ticks(20);
        check("the chunks of the voyage are let go", gone == MARKS.size(), gone + " of " + MARKS.size() + " marked chunks"); StringBuilder where = new StringBuilder();
        for (BlockPos p : MARKS) if (!get(() -> l.getChunk(p).getBlockState(p).is(Blocks.GOLD_BLOCK))) { lost++; where.append(p.toShortString()).append("; "); }
        check("every edit is there when the chunk comes back", lost == 0 && MARKS.size() > 120, lost + " lost of " + MARKS.size() + " " + where); int n = held.size();
        check("chunks do not pile up", held.get(n - 1) < held.get(1) * 1.5 + 500, held + ""); check("memory does not grow with the way", heap.get(n - 1) < heap.get(1) + 500, heap + " MB");
        for (int i = 0; i < 12; i++) { hop(sea.x + 5000 + i * 400, sea.z + 9000); ticks(60); mark(sea.x + 5000 + i * 400, sea.z + 9000); } // and out at once: these are still being let go when the server stops
        java.nio.file.Files.write(marks(), MARKS.stream().map(p -> p.getX() + " " + p.getY() + " " + p.getZ()).toList()); note(MARKS.size() + " marks written down for the second start");
    }
    private static void voyageAgain() throws Exception {
        List<String> all = java.nio.file.Files.readAllLines(marks()); int lost = 0; StringBuilder where = new StringBuilder(); for (String s : all) { int[] c = Arrays.stream(s.split(" ")).mapToInt(Integer::parseInt).toArray(); BlockPos p = new BlockPos(c[0], c[1], c[2]); if (!get(() -> l.getChunk(p).getBlockState(p).is(Blocks.GOLD_BLOCK))) { lost++; where.append(s).append("; "); } }
        check("every edit is there after the restart", lost == 0 && all.size() > 120, lost + " lost of " + all.size() + " " + where);
    }
    /** Sea made quickly around a place, so that a test does not wait for what a player alone would get. */
    private static double make(Vec3 at, int reach) throws Exception {
        int cx = (int) Math.floor(at.x) >> 4, cz = (int) Math.floor(at.z) >> 4; long t0 = System.nanoTime(); on(() -> { for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) { ChunkPos c = new ChunkPos(cx + x, cz + z); l.getChunkSource().addRegionTicket(READY, c, 0, c); } });
        while (!get(() -> { for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) if (l.getChunkSource().getChunkNow(cx + x, cz + z) == null) return false; return true; })) { Thread.sleep(100); if (System.nanoTime() - t0 > 240e9) return -1; }
        return (System.nanoTime() - t0) / 1e9;
    }
    /**
     * More papers may never be slower: 60 seconds straight into sea that nobody has seen, with 25, 50, 75 and 100, twice over in turn on one machine, every ship from the same start. Counts the ticks she
     * stands although sea goes on being made.
     */
    private static final int[] ORDER = Arrays.stream(System.getProperty("endlessocean.upgradetest.order", "25,100,50,75,100,75,50,25").split(",")).mapToInt(Integer::parseInt).toArray();
    private static void pace() throws Exception {
        Map<Integer, List<Double>> all = new TreeMap<>(); int k = 0, stops = 0; long t0 = System.nanoTime(); for (int n : ORDER) for (int turn = 0; turn < 4; turn++) {
            if (System.nanoTime() - t0 > 1080e9) break; Vec3 at = lane(sea.add(-3600 + k % 9 * 900, 0, 1200 + k / 9 * 1600), 900); k++; at(at); double took = make(at, 4); sail(at, n); on(() -> ClientDemo.sails(l, v, true)); Vec3 from = v.at; fresh(); int stood = 0, land = 0, before = Unloads.waited; Vec3 half = from; double swing = 0, last = 0; List<String> way = new ArrayList<>(); List<Vec3> p = places();
            for (int i = 0; i < 240 && land < 8 && v.struckTimes == 0; i++) { ticks(5); double q = v.speed(); if (i > 20 && Math.abs(q) < .5) stood++; if (i > 40) swing += Math.abs(q - last); last = q; if (i == 120) half = v.at; if (v.shore < 60) land++; if (i % 20 == 19) way.add(f(v.speed()) + "/" + f(v.rate) + "/" + (int) v.lead); }
            double mean = v.at.subtract(from).horizontalDistance() / 60, off = moved(p); if (off > 1) check("nobody is lost in new sea with " + n, false, f(off) + who);
            if (land >= 8 || v.struckTimes > 0) { note(n + " papers: something stands in her way after " + (int) v.at.subtract(from).horizontalDistance() + " blocks, another lane"); away(); continue; }
            all.computeIfAbsent(n, q -> new ArrayList<>()).add(mean); stops += stood; note(n + " papers in new sea: " + f(mean) + " blocks a second over a minute, " + f(v.at.subtract(half).horizontalDistance() / 29.75) + " in the second half of it, unloads left for the next tick " + (Unloads.waited - before) + ", stood " + stood / 4. + " s, changed her pace by " + f(swing) + " in all, moved " + f(off) + ", hardest " + f(brake) + "; start made in " + f(took) + " s; speed, rate and sea ahead every five seconds " + way); away(); break;
        }
        Map<Integer, Double> mean = new TreeMap<>(); all.forEach((n, m) -> mean.put(n, m.stream().mapToDouble(q -> q).average().orElse(0))); StringBuilder b = new StringBuilder(); mean.forEach((n, m) -> b.append(n).append(": ").append(f(m)).append("  "));
        for (int n : Arrays.stream(ORDER).distinct().toArray()) if (!mean.containsKey(n)) { check(n + " papers were measured", false, "no free lane"); return; } if (mean.containsKey(50) && mean.containsKey(100)) check("100 papers are clearly faster than 50 in new sea", mean.get(100) > mean.get(50) * 1.15, all + ""); if (mean.containsKey(25)) for (int n : new int[]{50, 75, 100}) if (mean.containsKey(n)) check(n + " papers are no slower than 25 in new sea", mean.get(n) >= mean.get(25) * .95, b.toString()); check("and nobody stands while sea is made", stops < 24, stops / 4. + " s in eight minutes");
    }

    // ---- who holds the sea back

    private static Object field(Object o, String n) throws Exception { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) try { var f = c.getDeclaredField(n); f.setAccessible(true); return f.get(o); } catch (NoSuchFieldException e) { /* further up */ } throw new NoSuchFieldException(n + " in " + o.getClass()); }
    private static String told(java.util.concurrent.Callable<String> c) { return get(() -> { try { return c.call(); } catch (Throwable t) { return t + ""; } }); }
    /** What the game itself knows about the chunks around a place: where each stands, who asks for it, which the player's queue is waiting for, and what the makers of chunks are doing. */
    private static void look(Vec3 at, String when) throws Exception {
        int cx = (int) Math.floor(at.x) >> 4, cz = (int) Math.floor(at.z) >> 4; var map = l.getChunkSource().chunkMap; Object dist = field(l.getChunkSource(), "distanceManager");
        note(when + ": " + told(() -> { StringBuilder b = new StringBuilder(); for (int z = -8; z <= 8; z++) { for (int x = -8; x <= 8; x++) { ChunkPos c = new ChunkPos(cx + x, cz + z); var h = l.getChunkSource().getChunkDebugData(c); b.append(l.isPositionEntityTicking(c.getMiddleBlockPosition(63)) ? 'T' : l.getChunkSource().getChunkNow(c.x, c.z) != null ? 'F' : h.contains("light") ? 'l' : h.contains("features") ? 'f' : h.contains("carvers") || h.contains("surface") || h.contains("noise") ? 'n' : h.contains("biomes") || h.contains("structure") ? 's' : '.'); } b.append('|'); } return b.toString(); }));
        note(when + ", player queue: " + told(() -> String.valueOf(field(dist, "ticketThrottler").getClass().getMethod("getDebugStatus").invoke(field(dist, "ticketThrottler")))) + "; to release " + told(() -> field(dist, "ticketsToRelease") + "") + "; main queue " + told(() -> String.valueOf(field(map, "queueSorter").getClass().getMethod("getDebugStatus").invoke(field(map, "queueSorter")))));
        note(when + ", tickets at the middle: " + told(() -> { var m = DistanceManager.class.getDeclaredMethod("getTicketDebugString", long.class); m.setAccessible(true); return m.invoke(dist, ChunkPos.asLong(cx, cz)) + " / four away " + m.invoke(dist, ChunkPos.asLong(cx + 4, cz)); }));
        Map<String, Integer> top = new TreeMap<>(); for (int i = 0; i < 40; i++) { Thread.sleep(25); Thread.getAllStackTraces().forEach((t, st) -> { String n = t.getName(); if (st.length == 0 || !(n.startsWith("Worker") || n.contains("worldgen") || n.contains("Server thread") || n.contains("light") || n.contains("Ocean"))) return; String at1 = "idle"; for (var e : st) { String c = e.getClassName(); if (c.startsWith("java.") || c.startsWith("jdk.") || c.contains("BlockableEventLoop")) continue; at1 = c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName(); break; } if (st[0].getMethodName().contains("park") || st[0].getMethodName().contains("wait")) at1 = "waits"; top.merge(n.replaceAll("[-#]?\\d+", "") + " " + t.getState() + " " + at1, 1, Integer::sum); }); }
        note(when + ", a second of its threads: " + top.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(14).map(e -> e.getValue() + "x " + e.getKey()).toList());
    }
    private static int alive(Vec3 at) { return get(() -> { int n = 0; for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (l.isPositionEntityTicking(BlockPos.containing(at.x + x * 16, 63, at.z + z * 16))) n++; return n; }); }
    /** Somebody who comes from far off, alone, and waits for the sea around them; then the same with the sea asked for directly. */
    private static void held() throws Exception {
        for (int round = 0; round < 3; round++) {
            Vec3 at = sea.add(4200 + round * 1500, 0, 3000); at(at); StringBuilder b = new StringBuilder(); boolean looked = false; int done = -1;
            for (int i = 1; i <= 24 && done < 0; i++) { ticks(100); int n = alive(at); b.append(n).append(' '); if (n == 49) done = i * 5; if (i == 8 && n < 49 || i == 24 && n < 49) { look(at, "round " + round + " after " + i * 5 + " s"); looked = true; } }
            note("round " + round + ", a player alone: " + (done < 0 ? "not all there after two minutes" : "all there after " + done + " s") + "; alive of 49 every five seconds: " + b); if (done > 0) continue;
            long t0 = System.nanoTime(); on(() -> { int cx = (int) Math.floor(at.x) >> 4, cz = (int) Math.floor(at.z) >> 4; for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { ChunkPos c = new ChunkPos(cx + x, cz + z); l.getChunkSource().addRegionTicket(READY, c, 2, c); } }); int n = 0; for (int i = 0; i < 600 && (n = alive(at)) < 49; i++) ticks(4);
            note("round " + round + ", then asked for directly: " + n + " of 49 after " + f((System.nanoTime() - t0) / 1e9) + " s"); if (n < 49) look(at, "round " + round + " still held");
        }
        // the way my tests used to go about it: one long hop after another, before the last sea was there. Does anything of the places left behind keep a place in the queue?
        for (int round = 0; round < 3; round++) {
            for (int h = 0; h < 8; h++) { at(sea.add(-6000 - round * 9000 - h * 900, 0, 6000)); ticks(30 + 10 * h); } Vec3 at = sea.add(-6000 - round * 9000, 0, 9000); at(at); StringBuilder b = new StringBuilder(); int done = -1;
            for (int i = 1; i <= 30 && done < 0; i++) { ticks(100); int n = alive(at); b.append(n).append(' '); if (n == 49) done = i * 5; if (n < 49 && (i == 6 || i == 30)) look(at, "hops " + round + " after " + i * 5 + " s"); }
            note("hops " + round + ": " + (done < 0 ? "not all there after 150 s" : "all there after " + done + " s") + "; alive of 49 every five seconds: " + b);
        }
        check("looked", true, "");
    }

    /** One of the Echo Warrior's own people, called ashore, brought aboard and signed on, at full speed. */
    private static void echo() throws Exception {
        if (!Echoes.present()) { note("Echo Warrior is not here"); return; } Vec3 at = lane(sea.add(-1800, 0, 0), 1000), land = at.add(0, 60, 0); at(at); make(at, 5); ItemStack[] box = new ItemStack[1]; Mob[] m = new Mob[1];
        on(() -> { for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) l.setBlock(BlockPos.containing(land).offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16); a.teleportTo(l, land.x, land.y, land.z, 0, 0); l.getChunkSource().move(a); }); ticks(40);
        String said = get(() -> { box[0] = EchoTest.box("lucerne_hale"); a.getInventory().clearContent(); a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box[0]); return Echoes.plain(a, box[0]); }); ticks(20);
        on(() -> { for (Entity e : l.getAllEntities()) if (e instanceof com.raftime.endlessocean.echo.Performer q && q.who().equals("lucerne_hale") && e instanceof Mob x && x.isAlive()) m[0] = x; }); check("an Echo comes", m[0] != null, said); if (m[0] == null) return;
        sail(at, 100); on(() -> { Crew.transfer(l, m[0], v); }); ticks(20); boolean signed = get(() -> { a.setPos(deck(-.5, 0)); return Crews.sign(a, m[0]); }); check("she signs on", signed && get(() -> Crews.hands(v.id).size()) == 1, signed + "");
        on(() -> ClientDemo.sails(l, v, true)); ticks(200); List<Vec3> p = places(); fresh(); ticks(800); double off = moved(p); check("a real Echo stays aboard with 100 papers and moves nobody", m[0].isAlive() && m[0].position().distanceTo(v.at) < 14 && off < .6, "her place " + get(() -> local(m[0])) + ", work " + Crews.duty(m[0]) + ", animals moved " + f(off) + ", " + state());
        p = places(); fresh(); on(() -> { BlockPos w = v.core.offset(0, 3, -6); l.setBlock(w, Reg.WHEEL.get().defaultBlockState(), 3); ShipControl.operate(a, w); ShipControl.station(a).right = true; }); ticks(200); on(() -> ShipControl.leave(a)); off = moved(p); check("and hard over", m[0].position().distanceTo(v.at) < 14 && off < .6, "moved " + f(off) + ", " + state()); on(() -> EchoTest.dismiss(l, box[0])); away();
    }
    private static final int RUN = Integer.getInteger("endlessocean.upgradetest.run", 420);
    /** She needs some 220 blocks to come to full speed with 100 papers and slows from about 90 before land. The run-up is made first, and the sea beyond as far as she looks (the end of it slows her too), and kept alive while she is on it, so that the speed at the end of it says nothing about how fast the machine makes sea. */
    private static void strip(Vec3 at, int blocks) throws Exception {
        int cx = (int) Math.floor(at.x) >> 4, cz = (int) Math.floor(at.z) >> 4, n = blocks / 16; long t0 = System.nanoTime(); on(() -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= n; z++) { ChunkPos c = new ChunkPos(cx + x, cz + z); l.getChunkSource().addRegionTicket(READY, c, 2, c); } });
        while (!get(() -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= n; z++) if (!l.isPositionEntityTicking(new BlockPos((cx + x) * 16 + 8, 63, (cz + z) * 16 + 8))) return false; return true; })) { Thread.sleep(200); if (System.nanoTime() - t0 > 240e9) { note("the run-up is not all there"); return; } }
        note("the run-up is there after " + f((System.nanoTime() - t0) / 1e9) + " s");
    }
    /** Into a cliff, a wall one block thick, a shoal and a beach that climbs out of the sea, all at full speed; and the beach without papers, to compare. */
    private static void rocks() throws Exception {
        String[] what = {"a cliff", "a wall one block thick", "a shoal", "a beach", "a beach without papers"}; int lossBefore = -1; for (int i : Arrays.stream(System.getProperty("endlessocean.upgradetest.rocks", "4,0,1,2,3").split(",")).mapToInt(Integer::parseInt).toArray()) {
            int k = i, papers = k == 4 ? 0 : SPEEDS[SPEEDS.length - 1]; Vec3 at = lane(sea.add(700 + i * 200, 0, 0), RUN + 270); if (papers > 0) strip(at, RUN + 500); at(at.add(0, 0, 110)); settle(); int x = (int) at.x, z = (int) at.z + RUN; at(new Vec3(x, 63, z)); settle();
            on(() -> { for (int dz = 0; dz <= 60; dz++) { if (k == 0 && dz > 6 || k == 1 && dz > 0) break; int top = k < 2 ? 90 : k == 2 ? 61 : 52 + dz / 2; for (BlockPos p : BlockPos.betweenClosed(x - 30, 48, z + dz, x + 30, top, z + dz)) l.setBlock(p, Blocks.OBSIDIAN.defaultBlockState(), 2); } });
            sail(at, papers); int blocks = get(() -> Ships.profile(v.sub(l)).blocks); double low = get(() -> v.at.y); on(() -> ClientDemo.sails(l, v, true)); List<Vec3> p = places(); fresh(); double far = -1e9, high = 0, met = 0; int still = 0; double[] off0 = {0, 0}; List<String> way = new ArrayList<>();
            for (int q = 0; q < 700 && still < 60; q++) { double before = v.speed(); ticks(2); if (v.shore > 2 && v.shore < 1e8 && v.speed() > 3) { double due = Math.min(9.35 * times(papers), Math.sqrt(2.3 * 2.3 + 12 * (v.shore - 2))); off0[0] = Math.max(off0[0], v.speed() - due); off0[1] = Math.max(off0[1], due - v.speed()); } if (q % 5 == 0 && way.size() < 90) way.add((int) (z - v.at.z) + ":" + f(v.speed()) + "/" + f(v.steady) + "/" + (v.soft > 1e8 ? "-" : f(v.soft)) + "/" + (v.shore > 1e8 ? "-" : (int) v.shore)); if (v.shore < 1 && met == 0) met = before; far = Math.max(far, v.at.z); high = Math.max(high, Math.abs(v.at.y - low)); still = v.at.z > at.z + 100 && Math.abs(v.speed()) < .3 ? still + 1 : 0; }
            if (get(UpgradeTest::gone)) { if (k == 4) { lossBefore = blocks; note("a ship without papers sank on the beach, met it at " + f(met) + ", struck " + v.struckTimes + ", the last blow at " + f(v.knock) + " broke " + v.knocked + " blocks, " + v.holes.size() + " holes"); away(); continue; } check(what[k] + " leaves her afloat", false, "she is gone: met it at " + f(met) + ", got to " + f(far - z) + ", sinking " + v.sinking + ", in the fleet " + (Fleet.of(l).get(v.id) == v) + ", water " + f(v.water) + ", struck " + v.struckTimes + ", the last blow at " + f(v.knock) + " broke " + v.knocked + " blocks, " + v.holes.size() + " holes"); away(); continue; }
            if (papers > 0) note(what[k] + ", run-up " + RUN + ", every half second blocks to go: speed/pace kept/allowed/land seen ahead " + way); int now = get(() -> v.sub(l) == null ? 0 : Ships.profile(v.sub(l)).blocks); double off = moved(p), lean = tilt; String d = "came at " + f(top) + ", met it at " + f(met) + ", her middle got to " + f(far - z) + " of it, at most " + f(high) + " up or down, lean " + f(lean) + ", " + blocks + " blocks before and " + now + " after, people and cows moved " + f(off) + ", hardest " + f(brake) + " a second";
            if (k == 4) { lossBefore = blocks - now; note("a beach without papers, to compare: " + d); away(); continue; }
            d += "; an ordinary ship lost " + lossBefore + " on the beach";
            boolean early = far < z - 40; if (early) d += "; something of the pack lay in her way"; check(what[k] + (papers == 0 ? "" : " at full speed"), (early && now == blocks || top > (papers == 0 ? 8 : 9.35 * times(papers) * .97)) && (k > 1 || far < z + 1) && high < 4 && lean < 25 && off < 1.5, d);
            // with papers she slows before land, by design: evenly, as the formula says, whole, and with full sail she still gets there
            if (papers > 0 && !early) check(what[k] + ": she slows evenly and still gets there", now == blocks && brake < 10 && off0[0] < 2.5 && far > z - 12, now + " of " + blocks + " blocks, at most " + f(off0[0]) + " faster and " + f(off0[1]) + " slower than the root of 2.3 squared and 12 times the way left, hardest " + f(brake) + " a second, her middle got to " + f(far - z));
            if (k < 2) { away(); continue; }
            // sails in, a hand on the wheel: she slips back into deep water and sails again
            fresh(); on(() -> { ClientDemo.sails(l, v, false); BlockPos w = v.core.offset(0, 3, -6); l.setBlock(w, Reg.WHEEL.get().defaultBlockState(), 3); ShipControl.operate(a, w); }); boolean was = v.aground; int took = 0; while (v.aground && took < 1200) { ticks(10); took += 10; }
            ticks(40); check(what[k] + " lets her go again", (was && !v.aground || !was && top > 3 /* she had come off by herself and was sailing along it */) && moved(p) < 1.5, "aground " + was + ", free after " + took / 20 + " s, her middle at " + f(v.at.z - z) + ", " + state()); on(() -> ShipControl.leave(a)); away();
        }
    }

    // ---------------------------------------------------------------- saved

    private static void saved() throws Exception { at(sea); settle(); Vessel q = get(() -> boat(a, sea)); ticks(10); on(() -> { int i = 0; for (Kind k : Kind.values()) Upgrades.set(l, q, k, new int[]{12, 345, 6789, 1}[i++]); Fleet.rename(l, q, "Ledger"); }); ticks(40); check("ready for the second start", q.name.equals("Ledger"), ""); }
    private static void again() { Vessel q = Fleet.of(l).all().stream().filter(x -> x.name.equals("Ledger")).findFirst().orElseThrow(); check("papers are saved with the ship", Upgrades.count(q, Kind.SPEED) == 12 && Upgrades.count(q, Kind.CANNON) == 345 && Upgrades.count(q, Kind.HULL) == 6789 && Upgrades.count(q, Kind.CREW) == 1, Arrays.toString(Arrays.stream(Kind.values()).mapToInt(k -> Upgrades.count(q, k)).toArray())); check("and work from the first tick", Math.abs(q.motion.quick - 1.3) < .02, f(q.motion.quick)); }
}
