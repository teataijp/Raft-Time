package com.raftime.endlessocean.test;

import com.raftime.endlessocean.*;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.ocean.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.ship.*;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Checks of the orders at the wheel, the ship's menu and the berths (-Dendlessocean.wheeltest=true). What is about Echoes needs the real mod and is left out without it. */
public final class WheelTest {
    private WheelTest() {}
    private static int checks, failed, wait = 40; private static boolean built, real; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l;
    private static BlockPos port; private static UUID ship; private static boolean repairs;
    private static final Map<Vessel, ServerPlayer> HELM = new LinkedHashMap<>(); private static Vec3 sea; private static Vessel a, b; private static ServerPlayer alice, bob; private static UUID id, id2; private static int n1; private static Entity old;

    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void note(String s) { System.out.println("[XTEST] note " + s); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r}); }
    /** Waits until something is so, at most this many ticks. */
    private static void until(int most, String n, java.util.function.BooleanSupplier c) { for (int i = 0; i < most / 10; i++) step(10, n, () -> { if (c.getAsBoolean()) while (!STEPS.isEmpty() && STEPS.peek()[1].equals(n)) STEPS.poll(); }); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) {
            built = true; srv = e.getServer(); l = srv.overworld(); srv.tickRateManager().setTickRate(100); real = Echoes.present(); if (!real) Echoes.standIn = EntityType.WOLF;
            try { if (Fleet.of(l).all().isEmpty()) script(); else reload(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t.toString()); }
        }
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (p.connection != null) p.connection.resetPosition();
        HELM.forEach((v, p) -> { ServerSubLevel s = v.sub(l); if (s != null) { ShipSpots.put(p, s, new Vec3(v.core.getX() + 0.5, v.core.getY() + 1, v.core.getZ() + 0.5)); l.getChunkSource().move(p); } });
        if (wait-- > 0) return; if (STEPS.isEmpty()) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); wait = Integer.MAX_VALUE; srv.halt(false); return; }
        Object[] s = STEPS.poll(); try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); } wait = STEPS.isEmpty() ? 1 : (int) STEPS.peek()[0];
    }

    // ---------------------------------------------------------------- tools

    private static BlockPos on(Vessel v, int x, int y, int z) { return v.core.offset(x, y, z); }
    private static void set(Vessel v, int x, int y, int z, BlockState s) { l.setBlock(on(v, x, y, z), s, 3); }
    private static Vessel hull(Vec3 at, ServerPlayer owner) {
        BlockPos c = BlockPos.containing(at.x, 180, at.z); List<BlockPos> all = new ArrayList<>(); for (int z = -6; z <= 6; z++) for (int x = -3; x <= 3; x++) for (int y = 0; y <= 2; y++) if (y == 0 || Math.abs(z) == 6 || Math.abs(x) == 3) all.add(c.offset(x, y, z));
        for (BlockPos p : all) l.setBlock(p, p.equals(c) ? Reg.RAFT_CORE.get().defaultBlockState().setValue(RaftCoreBlock.FACING, Direction.SOUTH) : Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
        Vessel v = Shipyard.assemble(l, all, c, Vessel.Kind.CREWED); v.owner = owner.getUUID(); v.ownerName = owner.getGameProfile().getName(); Shipyard.afloat(l, v, new Vec3(at.x, 63, at.z));
        set(v, 0, 1, -5, Blocks.CHEST.defaultBlockState()); set(v, 0, 1, 2, Reg.WHEEL.get().defaultBlockState().setValue(ShipWheelBlock.FACING, Direction.SOUTH)); set(v, 2, 1, 0, Reg.ANCHOR_WINCH.get().defaultBlockState()); HELM.put(v, owner); return v;
    }
    private static Item item(String n) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", n)); }
    private static Object ask(String cls, String m, Object... args) { try { for (var q : Class.forName("com.yuriscat.echowarrior." + cls).getMethods()) if (q.getName().equals(m) && q.getParameterCount() == args.length) { boolean fits = true; for (int i = 0; i < args.length; i++) fits &= q.getParameterTypes()[i].isPrimitive() || q.getParameterTypes()[i].isInstance(args[i]); if (fits) return q.invoke(null, args); } throw new NoSuchMethodException(m); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }
    static ItemStack summoner(String relic) { ItemStack s = new ItemStack(item("test_echo_summoner")); ask("compat.item.EchoSummonerItem1211", "setRelicStack", s, new ItemStack(item(relic))); ask("compat.item.SummonerFuel1211", "setAmount", s, ask("compat.item.SummonerFuel1211", "capacity")); return s; }
    /** A summoner fresh from the table with a relic put into it. */
    static ItemStack crafted(String relic) { ItemStack s = new ItemStack(item("test_echo_summoner")); if (relic != null) ask("compat.item.EchoSummonerItem1211", "setRelicStack", s, new ItemStack(item(relic))); return s; }
    private static int fuel(ItemStack s) { return (int) ask("compat.item.SummonerFuel1211", "amount", s); }
    private static ItemStack relic(ItemStack s) { return (ItemStack) ask("compat.item.EchoSummonerItem1211", "relicStack", s); }
    private static boolean held(ServerPlayer p) { return ShipControl.operate(p, on(a, 0, 1, 2)); }
    private static AbstractContainerMenu menu(ServerPlayer p) { held(p); CrewNet.act(p, CrewNet.Act.MENU); return p.containerMenu; }
    private static void click(ServerPlayer p, int slot, int button, ClickType t) { p.containerMenu.clicked(slot, button, t, p); p.containerMenu.broadcastChanges(); }
    private static final int BERTH = 1, HOTBAR = 40;
    private static Berths berths() { return Berths.of(srv); }
    /** Every place a summoner of this name could be in: pockets, hands, berths and the open sea. */
    private static int copies(UUID who) {
        int n = 0; for (ServerPlayer p : srv.getPlayerList().getPlayers()) { for (ItemStack s : p.getInventory().items) if (is(s, who)) n++; for (ItemStack s : p.getInventory().offhand) if (is(s, who)) n++; if (is(p.containerMenu.getCarried(), who)) n++; }
        for (Vessel v : Fleet.of(l).all()) for (int i = 0; i < Berths.MOST; i++) if (is(berths().in(v.id, i), who)) n++; if (ship != null && Port.stored(ship)) for (int i = 0; i < Berths.MOST; i++) if (is(berths().in(ship, i), who)) n++; for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.item.ItemEntity x && is(x.getItem(), who)) n++; return n;
    }
    private static boolean is(ItemStack s, UUID who) { return Echoes.summoner(s) && who.equals(Echoes.id(s)); }
    private static List<Entity> echoes(UUID owner) { List<Entity> out = new ArrayList<>(); for (Entity e : l.getAllEntities()) if (Echoes.real(e) && e.isAlive() && owner.equals(Echoes.owner(e))) out.add(e); return out; }
    private static boolean aboard(Entity m, Vessel v) { return m != null && m.isAlive() && Ships.under(m) == v.sub(l); }
    private static String how() { return "states " + java.util.stream.IntStream.range(0, 4).mapToObj(i -> "" + berths().state(a.id, i)).toList() + ", Echoes " + echoes(alice.getUUID()).stream().map(e -> e + " " + (a.sub(l) == null ? "" : e.position().subtract(a.at))).toList() + ", hands " + Crews.hands(a.id).size(); }

    // ---------------------------------------------------------------- the script

    private static void script() {
        step(0, "world", () -> {
            Atlas t = Isles.of(l); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); CrewConfig.ENEMIES.set(false);
            search: for (int r = 2200; r < 9000; r += 100) for (int k = 0; k < 24; k++) { int x = (int) (Math.cos(k * .2618) * r), z = (int) (Math.sin(k * .2618) * r); if (Ocean.chart(l, x, z, 500).length > 0) continue; boolean deep = true; for (int q = -120; q <= 120 && deep; q += 24) for (int w = -120; w <= 120 && deep; w += 24) deep = t.ground(x + w, z + q) < 50; if (deep) { sea = new Vec3(x, 63, z); break search; } }
            check("open water found", sea != null, sea + ", Echo Warrior present: " + real); alice = ShipTest.mock(srv, "Alice"); bob = ShipTest.mock(srv, "Bob"); for (ServerPlayer p : List.of(alice, bob)) { p.setGameMode(GameType.SURVIVAL); p.setInvulnerable(true); p.setNoGravity(true); p.teleportTo(l, sea.x, 90, sea.z, 0, 0); l.getChunkSource().move(p); }
        });
        until(6000, "sea", () -> { for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (!l.hasChunk(((int) sea.x >> 4) + x, ((int) sea.z >> 4) + z)) return false; return true; });
        step(40, "launch", () -> a = hull(sea, alice)); step(5, "launch two", () -> b = hull(sea.add(24, 0, 0), bob));

        // ---- the wheel
        step(60, "wheel", () -> {
            CrewNet.act(alice, CrewNet.Act.ANCHOR); check("nobody gives orders away from the wheel", !a.anchorDown, ""); check("the wheel is taken", held(alice), "");
            CrewNet.act(alice, CrewNet.Act.ANCHOR); check("the anchor drops from the wheel", a.anchorDown, ""); CrewNet.act(alice, CrewNet.Act.ANCHOR); check("and is raised again", !a.anchorDown, "");
            CrewNet.name(alice, "  Grey §4Gull  "); check("the ship is named", a.name.equals("Grey 4Gull") || a.name.equals("Grey Gull"), "'" + a.name + "'"); CrewNet.name(alice, "x".repeat(60)); check("a long name is cut", a.name.length() == 32, a.name.length() + ""); CrewNet.name(alice, "Grey Gull");
            CrewNet.act(alice, CrewNet.Act.REPAIRS); check("without a crew there is nobody to order about", !Berths.repairs(l, a.id), "");
            held(bob); CrewNet.name(bob, "Stolen"); CrewNet.act(bob, CrewNet.Act.MENU); CrewNet.act(bob, CrewNet.Act.ANCHOR); check("a stranger at the wheel changes nothing", a.name.equals("Grey Gull") && !a.anchorDown && bob.containerMenu == bob.inventoryMenu, a.name); ShipControl.leave(bob);
        });
        step(5, "menu", () -> {
            AbstractContainerMenu m = menu(alice); check("the ship menu opens", m instanceof ShipMenu, m.getClass().getSimpleName()); if (!(m instanceof ShipMenu s)) return; check("with berths only where Echo Warrior is", m.slots.size() == (real ? 53 : 41), m.slots.size() + " slots");
            var k = s.book(); check("it tells the truth about a sound ship", k.name().equals("Grey Gull") && k.mine() && k.figures()[0] == Ships.profile(a.sub(l)).blocks && k.figures()[2] == 100 && k.figures()[4] == 0 && k.figures()[8] == Crews.berths(l, a), Arrays.toString(k.figures()) + " needs " + Arrays.toString(k.needs()));
            ShipDurability.damage(l, on(a, 1, 0, -2), 30, ShipDurability.Cause.PLAYER); l.destroyBlock(on(a, -1, 0, -2), false);
        });
        step(10, "book", () -> { var k = ((ShipMenu) alice.containerMenu).book(); check("and about a damaged one", k.figures()[2] < 100 && k.figures()[3] == 1 && k.figures()[4] == 1, Arrays.toString(k.figures())); check("the wheel is still held with the menu open", ShipControl.station(alice) != null, ""); });

        // ---- the hull slot
        step(1, "hull", () -> {
            int bar = alice.containerMenu.slots.size() - 13; alice.getInventory().setItem(0, new ItemStack(Items.NETHERITE_BLOCK)); click(alice, bar, 0, ClickType.PICKUP); click(alice, 0, 0, ClickType.PICKUP); check("the hull slot takes nothing but fittings", Fittings.fitted(a).isEmpty() && alice.containerMenu.getCarried().is(Items.NETHERITE_BLOCK), ""); alice.containerMenu.setCarried(ItemStack.EMPTY);
            alice.getInventory().setItem(0, new ItemStack(Reg.NETHERITE_HULL.get())); click(alice, bar, 0, ClickType.QUICK_MOVE); check("a reinforced hull is fitted", Fittings.armoured(a) && alice.getInventory().getItem(0).isEmpty(), Fittings.fitted(a) + "");
            click(alice, 0, 0, ClickType.QUICK_MOVE); check("and comes off again", !Fittings.armoured(a) && alice.getInventory().countItem(Reg.NETHERITE_HULL.get()) == 1, ""); alice.getInventory().clearContent(); alice.closeContainer();
        });
        if (real) echoes(); else orders(() -> { for (int i = 0; i < 3; i++) { TamableAnimal t = EntityType.WOLF.create(l); t.setTame(true, true); t.setOwnerUUID(alice.getUUID()); Vec3 w = Crew.world(l, on(a, 1 - i, 1, -2 - i)); t.moveTo(w.x, w.y - 0.4, w.z); l.addFreshEntity(t); } }, () -> { for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.Wolf m) Crews.sign(alice, m); });
        step(20, "end", () -> alice.closeContainer());
    }

    /** Repairs first: an enemy on deck and a mark are left for later, everybody works; then free duties again. */
    private static void orders(Runnable hire, Runnable sign) {
        step(20, "hire", hire); step(40, "sign", sign);
        step(20, "repairs", () -> {
            n1 = Crews.hands(a.id).size(); check("there is a crew", n1 >= 2, how()); held(alice); CrewNet.act(alice, CrewNet.Act.REPAIRS); check("the order is given from the wheel", Berths.repairs(l, a.id), "");
            ((ChestBlockEntity) l.getBlockEntity(on(a, 0, 1, -5))).setItem(0, new ItemStack(Items.OAK_PLANKS, 40)); for (int x = -2; x <= 2; x += 2) { ShipDurability.damage(l, on(a, x, 0, -3), 30, ShipDurability.Cause.PLAYER); l.destroyBlock(on(a, x, 0, 4), false); }
            srv.setPvpAllowed(true); if (!real) Echoes.testStyle = Echoes.CONFLICT; Crews.point(alice, b.id);
        });
        step(25, "at work", () -> { var d = Crews.hands(a.id).stream().map(Crews::duty).toList(); check("every hand mends or patches", !d.isEmpty() && d.stream().allMatch(x -> x.equals("MEND") || x.equals("PATCH")), d + ""); });
        until(1500, "mending", () -> a.holes.isEmpty() && a.damage.isEmpty());
        step(40, "mended", () -> { check("all holes are closed and all blocks whole", a.holes.isEmpty() && a.damage.isEmpty(), a.holes.size() + " holes, " + a.damage.size() + " worn"); var d = Crews.hands(a.id).stream().map(Crews::duty).toList(); check("then they stand by, and nobody has gone boarding", d.stream().allMatch("REST"::equals) && Crews.hands(a.id).stream().allMatch(m -> a.id.equals(Crews.place(m))), d + ""); held(alice); CrewNet.act(alice, CrewNet.Act.FREE); check("free duties end it", !Berths.repairs(l, a.id), ""); });
    }

    private static void echoes() {
        // ---- in
        step(5, "in", () -> {
            ItemStack s = summoner("roman_legionary_relic"); id = Echoes.id(s); n1 = fuel(s); alice.getInventory().setItem(0, s); menu(alice); click(alice, HOTBAR, 0, ClickType.PICKUP); click(alice, BERTH, 0, ClickType.PICKUP);
            check("a summoner goes into a berth", is(berths().in(a.id, 0), id) && alice.containerMenu.getCarried().isEmpty(), ""); alice.getInventory().setItem(1, new ItemStack(Items.DIAMOND)); click(alice, HOTBAR + 1, 0, ClickType.PICKUP); click(alice, BERTH + 1, 0, ClickType.PICKUP); check("and nothing else does", berths().in(a.id, 1).isEmpty() && alice.containerMenu.getCarried().is(Items.DIAMOND), ""); alice.containerMenu.setCarried(ItemStack.EMPTY);
        });
        until(200, "coming", () -> berths().state(a.id, 0) == Berths.ABOARD);
        step(40, "aboard", () -> { var e = echoes(alice.getUUID()); check("its Echo stands on deck and has signed on", e.size() == 1 && aboard(e.get(0), a) && Crews.hands(a.id).contains(e.get(0)), how()); check("which costs no fuel", fuel(berths().in(a.id, 0)) == n1, n1 + " to " + fuel(berths().in(a.id, 0))); check("there is one summoner", copies(id) == 1, copies(id) + ""); check("its owner stands where they stood", aboard(alice, a), alice.position() + ""); });
        step(1, "hint", () -> { if (Crews.hands(a.id).isEmpty()) return; Crews.sign(alice, Crews.hands(a.id).get(0)); check("a click on deck does not sign off an Echo that has a berth", Crews.hands(a.id).size() == 1, ""); });

        // ---- out
        step(1, "out", () -> { menu(alice); n1 = fuel(berths().in(a.id, 0)); click(alice, BERTH, 0, ClickType.PICKUP); });
        step(20, "gone", () -> { ItemStack c = alice.containerMenu.getCarried(); check("taking it out sends the Echo home", echoes(alice.getUUID()).isEmpty() && Crews.hands(a.id).isEmpty(), how()); check("the item comes back with relic and fuel", is(c, id) && !relic(c).isEmpty() && fuel(c) == n1, c + " fuel " + fuel(c) + " of " + n1); });
        step(1, "close", () -> { alice.closeContainer(); check("closing the menu with it in hand neither loses nor doubles it", copies(id) == 1 && alice.getInventory().items.stream().anyMatch(s -> is(s, id)), copies(id) + ""); });
        step(20, "again", () -> { menu(alice); int i = 0; while (!is(alice.getInventory().getItem(i), id)) i++; ItemStack s = alice.getInventory().getItem(i); alice.getInventory().setItem(i, ItemStack.EMPTY); alice.getInventory().setItem(3, s); click(alice, HOTBAR + 3, 0, ClickType.QUICK_MOVE); check("a shift click puts it back", is(berths().in(a.id, 0), id) && copies(id) == 1, copies(id) + ""); });
        until(300, "coming again", () -> berths().state(a.id, 0) == Berths.ABOARD);
        step(5, "swap", () -> { check("and calls it again", aboard(Crews.hands(a.id).isEmpty() ? null : Crews.hands(a.id).get(0), a), how()); menu(alice); ItemStack s = summoner("aztec_warrior_relic"); id2 = Echoes.id(s); alice.getInventory().setItem(5, s); click(alice, BERTH, 5, ClickType.SWAP); check("a number key exchanges two summoners", is(berths().in(a.id, 0), id2) && is(alice.getInventory().getItem(5), id) && copies(id) == 1 && copies(id2) == 1, ""); });
        until(300, "exchange", () -> berths().state(a.id, 0) == Berths.ABOARD);
        step(5, "exchanged", () -> { var e = echoes(alice.getUUID()); check("the one goes and the other comes", e.size() == 1 && EntityType.getKey(e.get(0).getType()).getPath().startsWith("aztec"), how()); click(alice, HOTBAR + 5, 0, ClickType.QUICK_MOVE); check("both have a berth", copies(id) == 1 && is(berths().in(a.id, 1), id), ""); ItemStack c = berths().in(a.id, 1).copy(); alice.getInventory().setItem(6, c); click(alice, HOTBAR + 6, 0, ClickType.QUICK_MOVE); check("a copy made in creative mode gets a name of its own", !is(berths().in(a.id, 2), id) && copies(id) == 1, ""); berths().state(a.id, 2); alice.closeContainer(); });
        step(30, "drop copy", () -> { menu(alice); click(alice, BERTH + 2, 0, ClickType.PICKUP); alice.containerMenu.setCarried(ItemStack.EMPTY); alice.closeContainer(); });
        until(300, "both", () -> berths().state(a.id, 1) == Berths.ABOARD);

        // ---- the Echo's own window
        step(5, "show", () -> { check("two Echoes at work", Crews.hands(a.id).size() == 2, how()); alice.getInventory().offhand.set(0, new ItemStack(Items.SHIELD)); alice.getInventory().setItem(2, ItemStack.EMPTY); menu(alice); alice.containerMenu.clickMenuButton(alice, 201); check("a right click opens Echo Warrior's own window", alice.containerMenu.getClass().getSimpleName().startsWith("SummonerMenu"), alice.containerMenu.getClass().getSimpleName()); });
        step(5, "equip", () -> {
            if (!alice.containerMenu.getClass().getSimpleName().startsWith("SummonerMenu")) return; note(alice.containerMenu.slots.size() + " slots, first " + alice.containerMenu.getSlot(0).getItem() + ", relic " + alice.containerMenu.getSlot(7).getItem()); check("it shows this Echo's relic", !alice.containerMenu.getSlot(7).getItem().isEmpty(), "");
            Item acc = null; for (Object o : (List<?>) ask("compat.ModContent1211", "accessories")) if (alice.containerMenu.getSlot(0).mayPlace(new ItemStack((Item) o))) { acc = (Item) o; break; } alice.containerMenu.setCarried(new ItemStack(acc)); click(alice, 0, 0, ClickType.PICKUP); note("accessory " + acc + ", carried now " + alice.containerMenu.getCarried()); check("equipment goes in", alice.containerMenu.getSlot(0).getItem().is(acc) && alice.containerMenu.getCarried().isEmpty(), ""); alice.containerMenu.setCarried(ItemStack.EMPTY); check("what is really in the offhand stays there", alice.getOffhandItem().is(Items.SHIELD), alice.getOffhandItem() + "");
        });
        step(5, "shut", () -> alice.closeContainer());
        step(5, "shown", () -> { check("closing it leads back to the ship menu", alice.containerMenu instanceof ShipMenu, alice.containerMenu.getClass().getSimpleName()); ItemStack s = berths().in(a.id, 1); var acc = (List<?>) ask("compat.item.EchoSummonerItem1211", "accessoryStacks", s); check("the equipment is kept", acc.stream().anyMatch(x -> !((ItemStack) x).isEmpty()), acc + ""); check("nothing was doubled", copies(id) == 1 && alice.getOffhandItem().is(Items.SHIELD), copies(id) + ""); alice.getInventory().offhand.set(0, ItemStack.EMPTY); });
        step(5, "dismiss", () -> { alice.containerMenu.clickMenuButton(alice, 201); alice.containerMenu.clickMenuButton(alice, 0); });
        step(5, "dismissed", () -> { alice.closeContainer(); });
        step(150, "resting", () -> { check("an Echo sent home from its window rests until it is called", berths().state(a.id, 1) == Berths.RESTING && echoes(alice.getUUID()).size() == 1, how()); if (!(alice.containerMenu instanceof ShipMenu)) menu(alice); alice.containerMenu.clickMenuButton(alice, 201); alice.containerMenu.clickMenuButton(alice, 0); });
        step(30, "called", () -> { check("called from its window it comes on deck, where the mod alone finds no ground", echoes(alice.getUUID()).size() == 2 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)), how()); alice.closeContainer(); });
        orders(() -> {}, () -> {});

        // ---- as they come from the crafting table: no fuel at all, a limit set on the server, their owner far away; several at once
        step(5, "bare", () -> {
            alice.closeContainer(); ItemStack s = crafted("viking_berserker_relic"); String said = Echoes.plain(alice, s); check("the mod by itself calls nobody without fuel", said.equals("NOT_ENOUGH_FUEL") && fuel(s) == 0, said);
            try { var m = Class.forName("com.yuriscat.echowarrior.config.TunerConfig").getDeclaredMethod("save", Map.class); m.setAccessible(true); m.invoke(null, Map.of("maxLivingEchoesPerController", 1.0, "maxSame", 1.0)); } catch (ReflectiveOperationException e) { note("limits could not be set: " + e); }
            menu(alice); alice.getInventory().setItem(0, s); alice.getInventory().setItem(1, crafted("roman_legionary_relic")); alice.getInventory().setItem(4, crafted("roman_legionary_relic")); for (int i : new int[]{0, 1, 4}) click(alice, HOTBAR + i, 0, ClickType.QUICK_MOVE);
        });
        step(5, "at once", () -> { check("three more without fuel, past the server's limits, stand on deck within a quarter of a second", echoes(alice.getUUID()).size() == 5 && Crews.hands(a.id).size() == 5 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)), how()); alice.closeContainer(); });
        step(20, "no relic", () -> { menu(alice); alice.getInventory().setItem(0, new ItemStack(item("test_echo_summoner"))); click(alice, HOTBAR, 0, ClickType.QUICK_MOVE); alice.getInventory().setItem(1, new ItemStack(item("aztec_warrior_relic"))); click(alice, HOTBAR + 1, 0, ClickType.QUICK_MOVE); });
        step(5, "said", () -> { check("a summoner without a relic says so", berths().state(a.id, 5) == Berths.NO_RELIC, berths().state(a.id, 5) + ""); for (int i = 2; i <= 5; i++) { click(alice, BERTH + i, 0, ClickType.PICKUP); alice.containerMenu.setCarried(ItemStack.EMPTY); } alice.getInventory().clearContent(); alice.closeContainer(); });
        step(5, "owner away", () -> { check("the others go again", echoes(alice.getUUID()).size() == 2, how()); HELM.put(a, bob); ShipControl.leave(alice); alice.teleportTo(l, a.at.x + 90, 90, a.at.z, 0, 0); l.getChunkSource().move(alice); for (Mob m : Crews.hands(a.id)) m.discard(); });
        until(1200, "without the owner", () -> Crews.hands(a.id).size() == 2);
        step(200, "stay", () -> { check("Echoes that vanish are called again though their owner is away, and stay aboard", echoes(alice.getUUID()).size() == 2 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)), how()); HELM.put(a, alice); });

        // ---- death
        step(5, "death", () -> { alice.closeContainer(); Mob m = Echoes.called(l, berths().in(a.id, 1)); for (int i = 0; i < 40 && m.isAlive(); i++) { m.invulnerableTime = 0; m.hurt(new net.minecraft.world.damagesource.DamageSource(l.damageSources().genericKill().typeHolder(), bob), 1e6f); } note("struck down: " + !m.isAlive()); if (m.isAlive()) m.kill(); });
        step(40, "fallen", () -> { var k = menu(alice) instanceof ShipMenu s ? s.book() : null; check("a fallen Echo has to recover, by the mod's own clock", berths().state(a.id, 1) == Berths.FALLEN && k.berths().get(1).secs() > 0, how() + " " + (k == null ? "" : k.berths())); check("and its summoner stays", copies(id) == 1, ""); alice.closeContainer(); });
        until(8000, "recover", () -> berths().state(a.id, 1) == Berths.ABOARD);
        step(5, "recovered", () -> check("then it is back by itself", berths().state(a.id, 1) == Berths.ABOARD && echoes(alice.getUUID()).size() == 2, how()));

        // ---- a second player
        step(5, "team", () -> {
            bob.closeContainer(); menu(bob); check("a stranger does not get the menu", bob.containerMenu == bob.inventoryMenu, ""); if (net.neoforged.fml.ModList.get().isLoaded("ftbteams")) return; var t = srv.getScoreboard().addPlayerTeam("wheel_test"); srv.getScoreboard().addPlayerToTeam("Alice", t); srv.getScoreboard().addPlayerToTeam("Bob", t);
            HELM.remove(b); ShipControl.leave(alice); ShipSpots.put(bob, a.sub(l), on(a, 1, 1, 1).getBottomCenter()); held(bob); CrewNet.act(bob, CrewNet.Act.MENU); check("a teammate does", bob.containerMenu instanceof ShipMenu, ""); if (!(bob.containerMenu instanceof ShipMenu)) return;
            click(bob, BERTH + 1, 0, ClickType.PICKUP); click(bob, BERTH + 1, 0, ClickType.QUICK_MOVE); click(bob, BERTH + 1, 4, ClickType.SWAP); click(bob, BERTH + 1, 0, ClickType.THROW); check("but cannot take somebody else's Echo", is(berths().in(a.id, 1), id) && copies(id) == 1 && bob.containerMenu.getCarried().isEmpty(), ""); bob.containerMenu.clickMenuButton(bob, 201); check("nor open its window", bob.containerMenu instanceof ShipMenu, "");
            ItemStack s = summoner("viking_berserker_relic"); bob.getInventory().setItem(0, s); id2 = Echoes.id(s); click(bob, HOTBAR, 0, ClickType.QUICK_MOVE); check("they may bring their own", is(berths().in(a.id, 2), id2), "");
        });
        until(300, "bob's", () -> berths().state(a.id, 2) == Berths.ABOARD);
        step(5, "send", () -> { if (net.neoforged.fml.ModList.get().isLoaded("ftbteams")) return; check("which comes aboard as theirs", echoes(bob.getUUID()).size() == 1 && Crews.hands(a.id).size() == 3, how()); bob.setGameMode(GameType.SPECTATOR); menu(alice); alice.containerMenu.clickMenuButton(alice, 102); alice.closeContainer(); });
        step(20, "sent", () -> { if (net.neoforged.fml.ModList.get().isLoaded("ftbteams")) return; check("the ship's owner can send it home", echoes(bob.getUUID()).isEmpty() && berths().in(a.id, 2).isEmpty(), ""); check("its summoner waits for an owner who cannot take it", berths().owed(bob.getUUID()) == 1 && copies(id2) == 0, ""); bob.setGameMode(GameType.SURVIVAL); });
        step(30, "paid", () -> { if (net.neoforged.fml.ModList.get().isLoaded("ftbteams")) return; check("and reaches them when they can", berths().owed(bob.getUUID()) == 0 && copies(id2) == 1 && bob.getInventory().items.stream().anyMatch(s -> is(s, id2)), ""); srv.getScoreboard().removePlayerTeam(srv.getScoreboard().getPlayerTeam("wheel_test")); });

        // ---- put away and called back, as the Port Bench does
        step(5, "stow", () -> Berths.stow(l, a.id)); step(1, "stowed", () -> { check("a ship that is put away sends her Echoes home and keeps their summoners", echoes(alice.getUUID()).isEmpty() && copies(id) == 1 && is(berths().in(a.id, 1), id), how()); Berths.launch(l, a.id); });
        until(600, "launched", () -> berths().state(a.id, 1) == Berths.ABOARD); step(5, "relaunched", () -> check("and has them back when she is launched", echoes(alice.getUUID()).size() == 2 && Crews.hands(a.id).size() == 2, how()));
        // ---- the same at a real bench, with a hull put in through the menu: stored, looked for, summoned, and summoned once more from the sea
        step(5, "plates", () -> { menu(alice); int bar = alice.containerMenu.slots.size() - 13, i = 0; while (!alice.getInventory().getItem(i).isEmpty()) i++; alice.getInventory().setItem(i, new ItemStack(Reg.NETHERITE_HULL.get())); click(alice, i < 9 ? bar + i : bar - 27 + i - 9, 0, ClickType.QUICK_MOVE); alice.closeContainer(); check("the hull goes in through the menu", Fittings.armoured(a), Fittings.fitted(a) + "");
            BlockPos c = BlockPos.containing(a.at.x, 64, a.at.z - 34); for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -2; y <= 0; y++) l.setBlock(c.offset(x, y, z), Blocks.STONE.defaultBlockState(), 3); port = c.above(); l.setBlock(port, Reg.PORT_BENCH.get().defaultBlockState(), 3); });
        step(40, "order", () -> { held(alice); CrewNet.act(alice, CrewNet.Act.REPAIRS); repairs = Berths.repairs(l, a.id); HELM.remove(a); ShipControl.leave(alice); ShipControl.leave(bob); bob.teleportTo(l, port.getX() - 1.5, port.getY(), port.getZ() + .5, 0, 0); alice.teleportTo(l, port.getX() + .5, port.getY(), port.getZ() + 1.5, 0, 0); });
        step(5, "store", () -> { ship = a.id; var no = Port.order(alice, port, ship, false); check("she is stored at a bench", no == null, no == null ? "" : no.getString()); });
        step(40, "is stored", () -> { check("her Echoes have gone home and both summoners lie with her, once", Port.stored(ship) && echoes(alice.getUUID()).isEmpty() && copies(id) == 1 && Echoes.summoner(berths().in(ship, 0)) && is(berths().in(ship, 1), id), "stored " + Port.stored(ship) + ", copies " + copies(id)); check("the hull too", Fittings.armoured(Port.record(ship)) && alice.getInventory().countItem(Reg.NETHERITE_HULL.get()) == 0, ""); });
        // longer than the menu waits before it gives up on a ship that has ended
        step(700, "summon", () -> { check("nothing was handed back meanwhile", berths().owed(alice.getUUID()) == 0 && copies(id) == 1, copies(id) + ""); var no = Port.order(alice, port, ship, true); check("she is summoned", no == null, no == null ? "" : no.getString()); });
        until(4000, "comes", () -> !Port.busy(ship)); step(5, "came", () -> { Vessel v = Fleet.find(srv, ship); check("she is there with summoners, hull and orders", v != null && Fittings.armoured(v) && copies(id) == 1 && Berths.repairs(l, ship) == repairs, "orders " + repairs + ", copies " + copies(id)); if (v != null) { a = v; HELM.put(a, alice); } });
        until(1200, "crew again", () -> Crews.hands(a.id).size() == 2 && berths().state(a.id, 1) == Berths.ABOARD); step(5, "crew is back", () -> check("the same two Echoes come back once their owner is aboard", echoes(alice.getUUID()).size() == 2 && Crews.hands(a.id).size() == 2 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)), how()));
        step(5, "sail off", () -> { HELM.remove(a); ShipControl.leave(alice); List<Entity> with = echoes(alice.getUUID()); List<Vec3> at = with.stream().map(e -> Ships.toLocal(a.sub(l).logicalPose(), e.position())).toList(); a.anchorDown = a.holding = false; Shipyard.afloat(l, a, new Vec3(sea.x + 90, 63, sea.z + 60)); for (int i = 0; i < with.size(); i++) { Vec3 w = Ships.toWorld(a.sub(l).logicalPose(), at.get(i)); with.get(i).teleportTo(w.x, w.y + .1, w.z); } alice.teleportTo(l, port.getX() + .5, port.getY(), port.getZ() + 1.5, 0, 0); });
        step(80, "call", () -> { var no = Port.order(alice, port, ship, true); check("called while at sea with her crew aboard", no == null, no == null ? "" : no.getString()); });
        until(4000, "moves", () -> !Port.busy(ship)); step(5, "moved", () -> { check("she comes with the crew on deck, the same two", Fleet.find(srv, ship) == a && Crews.hands(a.id).size() == 2 && echoes(alice.getUUID()).size() == 2 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)) && copies(id) == 1, how()); HELM.put(a, alice); if (repairs) { held(alice); CrewNet.act(alice, CrewNet.Act.FREE); } });
        until(600, "settled in", () -> berths().state(a.id, 0) == Berths.ABOARD && berths().state(a.id, 1) == Berths.ABOARD);

        // ---- out of the loaded world and back
        step(5, "leave", () -> { HELM.clear(); for (ServerPlayer p : List.of(alice, bob)) { ShipControl.leave(p); p.teleportTo(l, sea.x + 1500, 120, sea.z, 0, 0); l.getChunkSource().move(p); } });
        until(2400, "unload", () -> a.sub(l) == null);
        step(200, "return", () -> { note("ship " + (a.sub(l) == null ? "unloaded" : "still loaded") + ", " + how()); check("nothing is lost with the ship out of sight", copies(id) == 1, ""); for (ServerPlayer p : List.of(alice, bob)) { p.teleportTo(l, a.at.x, 80, a.at.z, 0, 0); l.getChunkSource().move(p); } });
        until(2400, "load", () -> a.sub(l) != null); step(20, "stand", () -> HELM.put(a, alice)); until(800, "crew loads", () -> Crews.hands(a.id).size() == 2 && berths().state(a.id, 0) == Berths.ABOARD && berths().state(a.id, 1) == Berths.ABOARD);
        step(60, "loaded", () -> check("the same two Echoes are aboard afterwards, not four and not none", echoes(alice.getUUID()).size() == 2 && Crews.hands(a.id).size() == 2 && echoes(alice.getUUID()).stream().allMatch(e -> aboard(e, a)), how()));

        // ---- sinking: with a second ship, so that the first is there for the restart
        step(5, "bob's ship", () -> { note("bob's ship is " + (b.sub(l) == null ? "not loaded" : "there")); HELM.put(b, bob); });
        // a crew is only called where the sea around the ship is alive, and a busy server takes its time to make it
        until(12000, "bob back", () -> b.sub(l) != null && l.isPositionEntityTicking(BlockPos.containing(b.at)));
        step(20, "berth", () -> { ShipControl.operate(bob, on(b, 0, 1, 2)); CrewNet.act(bob, CrewNet.Act.MENU); int i = 0; while (i < 36 && !Echoes.summoner(bob.getInventory().getItem(i))) i++; if (i == 36) { ItemStack s = summoner("viking_berserker_relic"); id2 = Echoes.id(s); bob.getInventory().setItem(i = 0, s); } ItemStack s = bob.getInventory().getItem(i); bob.getInventory().setItem(i, ItemStack.EMPTY); bob.getInventory().setItem(0, s); click(bob, HOTBAR, 0, ClickType.QUICK_MOVE); bob.closeContainer(); });
        until(300, "crew two", () -> berths().state(b.id, 0) == Berths.ABOARD); step(5, "sink", () -> { check("the other ship has her Echo", echoes(bob.getUUID()).size() == 1, berths().state(b.id, 0) + ", loaded " + b.loaded(l) + ", sea alive " + l.isPositionEntityTicking(BlockPos.containing(b.at))); b.sinking = true; });
        step(40, "sunk", () -> check("when a ship goes down her summoners go back to their owners", copies(id2) == 1 && bob.getInventory().items.stream().anyMatch(s -> is(s, id2)) && echoes(bob.getUUID()).isEmpty() && berths().in(b.id, 0).isEmpty(), copies(id2) + " copies"));
        step(5, "orders kept", () -> { held(alice); CrewNet.act(alice, CrewNet.Act.REPAIRS); note("left aboard: " + how()); });
    }

    private static void reload() {
        a = Fleet.of(l).all().stream().filter(v -> v.ownerName.equals("Alice")).findFirst().orElseThrow(); step(5, "back", () -> { alice = ShipTest.mock(srv, "Alice"); alice.setGameMode(GameType.SURVIVAL); alice.setNoGravity(true); alice.teleportTo(l, a.at.x, a.at.y + 6, a.at.z, 0, 0); l.getChunkSource().move(alice); HELM.put(a, alice); check("the ship keeps her name", a.name.equals("Grey Gull"), a.name); });
        if (!real) { step(200, "end", () -> {}); return; }
        until(1200, "crew loads", () -> Crews.hands(a.id).size() == 2 && berths().state(a.id, 0) == Berths.ABOARD && berths().state(a.id, 1) == Berths.ABOARD);
        step(100, "after a restart", () -> { check("after a restart both summoners lie in their berths", Echoes.summoner(berths().in(a.id, 0)) && Echoes.summoner(berths().in(a.id, 1)), ""); check("their Echoes are aboard, each once", echoes(alice.getUUID()).size() == 2 && Crews.hands(a.id).size() == 2, how()); check("and the order still stands", Berths.repairs(l, a.id), ""); });
        step(5, "take", () -> { menu(alice); click(alice, BERTH + 1, 0, ClickType.QUICK_MOVE); }); step(20, "taken", () -> check("a summoner taken out after a restart sends its Echo home", echoes(alice.getUUID()).size() == 1 && alice.getInventory().items.stream().anyMatch(Echoes::summoner), how()));
    }
}
