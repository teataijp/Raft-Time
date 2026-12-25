package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.ship.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * The summoners that lie in a ship's berths, by the ship's id, and what her crew has been told to do. The items are here and nowhere else:
 * a menu shows them, the ship's end sends them back to whoever they came from. All about an Echo itself stays in Echo Warrior's own records.
 */
public final class Berths extends SavedData {
    public static final int MOST = 12;
    /** What a berth has to say. */
    public static final int EMPTY = 0, ABOARD = 1, FALLEN = 2, RESTING = 3, NO_RELIC = 4, NO_FUEL = 5, LIMIT = 6, OWNER_AWAY = 7, COMING = 8, NO_ROOM = 9;

    static final class Board {
        final ItemStack[] items = new ItemStack[MOST]; final UUID[] by = new UUID[MOST]; final String[] name = new String[MOST]; final boolean[] rest = new boolean[MOST]; boolean repairs;
        // only while running
        final int[] state = new int[MOST], wait = new int[MOST]; final long[] next = new long[MOST], fell = new long[MOST]; final int[] told = new int[MOST], fuel = new int[MOST]; boolean ready; int missing;
        Board() { Arrays.fill(items, ItemStack.EMPTY); Arrays.fill(name, ""); Arrays.fill(fuel, -1); }
        boolean bare() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
        void clear(int i) { items[i] = ItemStack.EMPTY; by[i] = null; name[i] = ""; rest[i] = false; state[i] = EMPTY; wait[i] = 0; next[i] = fell[i] = 0; told[i] = 0; fuel[i] = -1; }
    }
    private final Map<UUID, Board> boards = new HashMap<>();
    /** Items on their way back to people who were not there to take them, or had no room. */
    private final Map<UUID, List<ItemStack>> owed = new HashMap<>();

    /** At a Port Bench a ship's crew goes home before she is put away, and comes back once she is afloat. */
    public static void init() { Port.onStore((l, v) -> stow(l, v.id)); Port.onSummon((l, v) -> launch(l, v.id)); }
    public static Berths of(MinecraftServer s) { return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Berths::new, Berths::load, null), "endlessocean_berths"); }
    Board board(UUID ship) { return boards.computeIfAbsent(ship, k -> new Board()); }
    Board look(UUID ship) { return boards.get(ship); }

    record Place(ServerLevel l, Vessel v) {}
    static Place ship(MinecraftServer s, UUID id) { for (ServerLevel l : s.getAllLevels()) { Vessel v = Fleet.of(l).get(id); if (v != null) return new Place(l, v); } return null; }

    // ---------------------------------------------------------------- orders

    public static boolean repairs(ServerLevel l, UUID ship) { Board b = of(l.getServer()).look(ship); return b != null && b.repairs; }
    public static void order(ServerLevel l, Vessel v, boolean repairs) {
        Berths a = of(l.getServer()); Board b = a.board(v.id); if (b.repairs == repairs) return; b.repairs = repairs; a.setDirty();
        Company c = Crews.company(v.id); if (repairs && c != null) c.recall(l);
    }

    // ---------------------------------------------------------------- in and out

    /** Puts a summoner into a berth, in somebody's name. */
    void arrive(ServerLevel l, UUID ship, int i, ItemStack s, Player who) {
        Board b = board(ship); b.clear(i); if (s.isEmpty()) { setDirty(); return; }
        UUID id = Echoes.id(s); for (Board o : boards.values()) for (int k = 0; k < MOST; k++) if (!o.items[k].isEmpty() && o.items[k] != s && Objects.equals(id, Echoes.id(o.items[k]))) { Echoes.rename(s); id = Echoes.id(s); }
        b.items[i] = s; b.by[i] = who.getUUID(); b.name[i] = who.getGameProfile().getName(); b.state[i] = COMING; hurry = true; if (id != null) Muster.of(l).add(ship, "s" + id); setDirty();
    }
    /** Takes a summoner out: its Echo goes home first, with all it carries. */
    ItemStack leave(ServerLevel l, UUID ship, int i) {
        Board b = look(ship); if (b == null || b.items[i].isEmpty()) return ItemStack.EMPTY; ItemStack s = b.items[i]; feed(l, b, i); sendHome(l, ship, s); b.clear(i); setDirty(); return s;
    }
    private static void sendHome(ServerLevel l, UUID ship, ItemStack s) {
        UUID id = Echoes.id(s); Company c = Crews.company(ship); String key = "s" + id;
        if (c != null) for (Sailor h : List.copyOf(c.hands.values())) if (h.key.equals(key)) Crews.discharge(h.mob);
        for (ServerLevel o : l.getServer().getAllLevels()) Muster.of(o).remove(ship, key); Echoes.home(l, s);
    }
    /** Sends one summoner back to whoever it belongs to. */
    void giveBack(ServerLevel l, UUID ship, int i) { Board b = look(ship); if (b == null || b.items[i].isEmpty()) return; UUID to = b.by[i]; ItemStack s = leave(l, ship, i); owed.computeIfAbsent(to, k -> new ArrayList<>()).add(s); pay(l.getServer()); }
    private void giveBackAll(ServerLevel l, UUID ship) { for (int i = 0; i < MOST; i++) giveBack(l, ship, i); }
    /** Hands over what is owed to people who are here, alive and have room for it. */
    private void pay(MinecraftServer srv) {
        for (var it = owed.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next(); ServerPlayer p = srv.getPlayerList().getPlayer(e.getKey()); if (p == null || !p.isAlive() || p.isSpectator()) continue; int n = 0;
            for (var k = e.getValue().iterator(); k.hasNext() && p.getInventory().getFreeSlot() >= 0; ) { p.getInventory().add(k.next()); k.remove(); n++; }
            if (n > 0) { setDirty(); p.displayClientMessage(Component.translatable("endlessocean.berth.returned", n), false); p.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1); }
            if (e.getValue().isEmpty()) { it.remove(); setDirty(); }
        }
    }
    public int owed(UUID who) { return owed.getOrDefault(who, List.of()).size(); }

    /** A ship is about to be put away or moved: her Echoes go home, their summoners stay with her. */
    public static void stow(ServerLevel l, UUID ship) {
        Berths a = of(l.getServer()); Board b = a.look(ship); if (b == null) return; b.ready = false; a.setDirty();
        for (int i = 0; i < MOST; i++) if (!b.items[i].isEmpty()) { feed(l, b, i); sendHome(l, ship, b.items[i]); b.state[i] = OWNER_AWAY; b.next[i] = l.getGameTime() + 60; }
    }
    /** She is back on the water. Her crew follows as soon as its owners are aboard. */
    public static void launch(ServerLevel l, UUID ship) {
        Berths a = of(l.getServer()); Board b = a.look(ship); if (b == null) return; b.ready = false; b.missing = 0; Arrays.fill(b.next, 0); hurry = true; a.setDirty();
        for (ItemStack s : b.items) if (!s.isEmpty()) Muster.of(l).add(ship, "s" + Echoes.id(s));
    }

    // ---------------------------------------------------------------- how many

    /** Hands who signed on by themselves and have no summoner in a berth. */
    static List<Sailor> guests(UUID ship, Board b) {
        Company c = Crews.company(ship); if (c == null) return List.of(); Set<String> in = keys(b); List<Sailor> out = new ArrayList<>(); for (Sailor s : c.hands.values()) if (!s.dead() && !in.contains(s.key)) out.add(s); return out;
    }
    static Set<String> keys(Board b) { Set<String> k = new HashSet<>(); if (b != null) for (ItemStack s : b.items) if (!s.isEmpty()) k.add("s" + Echoes.id(s)); return k; }
    /** Places taken, whether by somebody on deck or by a summoner whose Echo is still away. */
    static int taken(ServerLevel l, UUID ship) { Board b = of(l.getServer()).look(ship); return keys(b).size() + guests(ship, b).size(); }
    /** Berths a summoner can go into: what the ship has, less those of people who signed on by themselves. */
    static int open(ServerLevel l, Vessel v, Board b) { return Math.min(MOST, Crews.berths(l, v)) - guests(v.id, b).size(); }
    public ItemStack in(UUID ship, int i) { Board b = look(ship); return b == null ? ItemStack.EMPTY : b.items[i]; }
    public int state(UUID ship, int i) { Board b = look(ship); return b == null ? EMPTY : b.state[i]; }

    // ---------------------------------------------------------------- ticking

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer srv = e.getServer(); if (!LOANS.isEmpty()) loans(srv); boolean now = srv.getTickCount() % 10 == 0; if (!now && !hurry || srv.tickRateManager().isFrozen()) return;
        // whoever has just been given a berth is on deck in the next tick
        hurry = false; if (now) { CrewNet.helm(srv); CrewNet.battles(srv); } Berths a = of(srv); if (!a.owed.isEmpty()) a.pay(srv); if (a.boards.isEmpty()) return;
        for (UUID id : List.copyOf(a.boards.keySet())) {
            Board b = a.boards.get(id); Place at = ship(srv, id);
            // a ship that is neither at sea nor stored has ended; a moment's grace while she changes worlds
            if (at == null) { if (Port.known(srv, id)) { b.missing = 0; continue; } if (++b.missing < 10) continue; a.giveBackAll(srv.overworld(), id); a.boards.remove(id); a.setDirty(); continue; }
            b.missing = 0; if (b.bare()) { if (!b.repairs) { a.boards.remove(id); a.setDirty(); } continue; }
            if (at.v.sinking) { a.giveBackAll(at.l, id); continue; }
            // the crew lives aboard whether or not anybody is there, as long as the sea around the ship is alive
            if (!at.v.loaded(at.l) || !at.l.isPositionEntityTicking(BlockPos.containing(at.v.at))) { b.ready = false; for (int i = 0; i < MOST; i++) if (!b.items[i].isEmpty() && hand(id, b.items[i]) == null && b.state[i] != RESTING) b.state[i] = OWNER_AWAY; continue; }
            // Echoes that were left aboard come back with their chunks, so those are not called again in the first seconds
            if (!b.ready) { b.ready = true; for (int i = 0; i < MOST; i++) if (!b.items[i].isEmpty() && b.state[i] != COMING && Echoes.active(at.l, b.items[i])) b.next[i] = at.l.getGameTime() + 80; }
            for (int i = 0; i < MOST; i++) if (!b.items[i].isEmpty()) a.see(at.l, at.v, b, i);
        }
    }
    private static Sailor hand(UUID ship, ItemStack s) { Company c = Crews.company(ship); if (c == null) return null; String key = "s" + Echoes.id(s); for (Sailor h : c.hands.values()) if (h.here() && h.key.equals(key)) return h; return null; }

    private static boolean hurry;
    /** Looks after one berth: whoever should be aboard and is not is called at once. */
    private void see(ServerLevel l, Vessel v, Board b, int i) {
        ItemStack s = b.items[i]; b.wait[i] = 0; long now = l.getGameTime(); Sailor h = hand(v.id, s); if (h != null) { b.state[i] = ABOARD; b.told[i] = 0; live(l, b, i, h, now); return; }
        boolean out = Echoes.active(l, s);
        if (out) { Mob m = Echoes.called(l, s); if (m != null && m.level() == l && m.position().distanceTo(v.at) < 64) { join(l, v, m); b.state[i] = ABOARD; b.rest[i] = false; setDirty(); return; } }
        if (!out && (b.rest[i] || lent(v.id, i))) { b.state[i] = RESTING; return; }
        if (Echoes.relic(l, s).isEmpty()) { b.state[i] = NO_RELIC; tell(l, b, i); return; }
        if (!out && b.state[i] == ABOARD) b.fell[i] = now + CrewConfig.RECOVERY.get() * 20L;
        b.wait[i] = Math.max(Echoes.recovery(l, s), (int) Math.max(0, (b.fell[i] - now + 19) / 20)); if (!out && b.wait[i] > 0) { b.state[i] = FALLEN; tell(l, b, i); return; }
        if (now < b.next[i]) return; summon(l, v, b, i); tell(l, b, i);
    }
    /** What a hand uses up in fuel is given back, and it recovers from its wounds while nothing is going on. */
    private void live(ServerLevel l, Board b, int i, Sailor h, long now) {
        if (now / 10 % 10 != i % 10) return; feed(l, b, i); if (h.job != Sailor.Job.FIGHT && h.job != Sailor.Job.GUN && h.mob.getHealth() < h.mob.getMaxHealth()) h.mob.heal(1);
    }
    private static void feed(ServerLevel l, Board b, int i) { int f = Echoes.fuel(l, b.items[i]); if (b.fuel[i] < f) b.fuel[i] = f; else if (f < b.fuel[i]) Echoes.refuel(l, b.items[i], b.fuel[i] - f); }
    private static final String[] SAYS = {"coming", "aboard", "fallen", "resting", "no_relic", "no_fuel", "limit", "away", "coming", "no_room"};
    /** Tells the owner once, in the chat, why an Echo is not on deck. */
    private static void tell(ServerLevel l, Board b, int i) {
        int w = b.state[i]; if (w == ABOARD || w == b.told[i]) return; b.told[i] = w; ServerPlayer p = l.getServer().getPlayerList().getPlayer(b.by[i]);
        if (p != null) p.displayClientMessage(Component.translatable("endlessocean.berth.why", b.items[i].getHoverName(), Component.translatable("endlessocean.berth." + SAYS[w], b.wait[i])), false);
    }
    private void summon(ServerLevel l, Vessel v, Board b, int i) {
        ItemStack s = b.items[i]; b.next[i] = l.getGameTime() + 100; b.fell[i] = 0; setDirty(); feed(l, b, i); String said = "NO_SAFE_POSITION"; int tries = 0;
        var who = l.getServer().getPlayerList().getPlayer(b.by[i]); var name = who != null ? who.getGameProfile() : new com.mojang.authlib.GameProfile(b.by[i], b.name[i].isEmpty() ? "Captain" : b.name[i]);
        List<BlockPos> deck = Crews.deck(l, v).main; for (int k = 0; k < deck.size() && tries < 4 && said.equals("NO_SAFE_POSITION"); k += Math.max(1, deck.size() / 4), tries++) said = Echoes.call(l, name, s, deck.get(k).getBottomCenter());
        if (said.equals("NO_SAFE_POSITION")) said = aloft(l, v, name, s);
        Mob m = said.equals("SUMMONED") || said.equals("RECALLED") ? Echoes.called(l, s) : null; if (m != null) { join(l, v, m); b.rest[i] = false; }
        b.state[i] = m != null ? ABOARD : switch (said) { case "NO_RELIC" -> NO_RELIC; case "NOT_ENOUGH_FUEL" -> NO_FUEL; case "LIMIT_REACHED" -> LIMIT; case "COOLDOWN" -> FALLEN; default -> NO_ROOM; };
        if (m == null) com.raftime.endlessocean.isles.Isles.LOG.warn("[Crews] {} could not be called aboard {}: {}", s.getHoverName().getString(), v.id, said);
    }
    /** Decks of slabs, stairs or carpets are no ground to the mod. Then a few stones high over the ship are, for the length of one call; nobody ever sees them. */
    private static String aloft(ServerLevel l, Vessel v, com.mojang.authlib.GameProfile who, ItemStack s) {
        BlockPos c = BlockPos.containing(v.at.x, l.getMaxBuildHeight() - 6, v.at.z); List<BlockPos> put = new ArrayList<>(); var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(); var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        try { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) { BlockPos p = c.offset(x, 0, z); if (l.getBlockState(p).isAir()) { l.setBlock(p, stone, 4 | 16); put.add(p); } } return Echoes.call(l, who, s, c.above().getBottomCenter()); }
        finally { for (BlockPos p : put) l.setBlock(p, air, 4 | 16); }
    }
    /** Takes a called Echo into the crew, on a free spot of the deck. */
    private static void join(ServerLevel l, Vessel v, Mob m) {
        if (Fleet.under(m) != v || !Sailor.onDeck(l, v, m)) {
            List<BlockPos> d = new ArrayList<>(Crews.deck(l, v).main); Collections.shuffle(d, new Random(l.random.nextLong())); BlockPos to = null; double far = -1; List<Mob> there = Crews.hands(v.id);
            for (BlockPos p : d.subList(0, Math.min(24, d.size()))) { Vec3 w = Crew.world(l, p); double n = 1e9; for (Mob o : there) n = Math.min(n, o.position().distanceToSqr(w)); for (ServerPlayer o : v.crew) n = Math.min(n, o.position().distanceToSqr(w)); if (n > far) { far = n; to = p; } }
            if (to == null && v.core != null) to = BlockPos.containing(ShipSpots.safeLocal(l, v.core)); if (to != null) Crew.transfer(l, m, v, to);
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.6, 0.3, 0.03);
        }
        Crews.enlist(m, v.id, false); Muster.of(l).add(v.id, Echoes.key(m)); l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.7f, 1.2f);
    }

    // ---------------------------------------------------------------- the Echo's own window

    /**
     * Echo Warrior's window works on a summoner in one of the player's inventory slots. While somebody looks at an Echo from the ship menu,
     * the inventory answers for its offhand slot with the stack in the berth (LentSlotMixin). Nothing is moved, so nothing can be lost or doubled.
     */
    static final int SLOT = Inventory.SLOT_OFFHAND;
    private static final class Loan { final UUID ship; final int i; final ItemStack s; AbstractContainerMenu menu; int said; boolean dismissed; Loan(UUID ship, int i, ItemStack s) { this.ship = ship; this.i = i; this.s = s; } }
    private static final Map<UUID, Loan> LOANS = new HashMap<>();
    public static boolean lending() { return !LOANS.isEmpty(); }
    /** The stack that stands in for this player's offhand, or null. */
    public static ItemStack lent(Player p) { if (!(p instanceof ServerPlayer s)) return null; Loan o = LOANS.get(p.getUUID()); return o == null || o.menu != null && s.containerMenu != o.menu ? null : of(s.server).in(o.ship, o.i); }
    private static boolean lent(UUID ship, int i) { for (Loan o : LOANS.values()) if (o.ship.equals(ship) && o.i == i) return true; return false; }

    /** Opens the window of an Echo for its owner. */
    static boolean show(ServerPlayer p, Vessel v, int i) {
        Berths a = of(p.server); Board b = a.look(v.id); if (b == null || i < 0 || i >= MOST || b.items[i].isEmpty() || !p.getUUID().equals(b.by[i])) return false;
        ItemStack s = b.items[i]; p.closeContainer(); Loan o = new Loan(v.id, i, s); LOANS.put(p.getUUID(), o);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> Echoes.menu(id, inv, SLOT, s), s.getHoverName()));
        if (p.containerMenu == p.inventoryMenu) { LOANS.remove(p.getUUID()); return false; } o.menu = p.containerMenu; o.said = Echoes.answer(o.menu); return true;
    }
    private static void loans(MinecraftServer srv) {
        Berths a = of(srv);
        for (UUID who : List.copyOf(LOANS.keySet())) {
            Loan o = LOANS.get(who); ServerPlayer p = srv.getPlayerList().getPlayer(who); Place at = ship(srv, o.ship); Board b = a.look(o.ship); a.setDirty();
            boolean there = p != null && b != null && b.items[o.i] == o.s && at != null && !at.v.sinking && at.l == p.level() && ShipMenu.near(at.l, at.v, p);
            if (p != null && p.containerMenu == o.menu) {
                if (!there) { p.closeContainer(); LOANS.remove(who); continue; }
                int said = Echoes.answer(o.menu); if (said == o.said) continue; o.said = said; int w = said & 255; o.dismissed = w == Echoes.DISMISSED;
                // the mod finds no ground under a ship's deck, and a hand of the ship needs no fuel, so the call from its window is answered here
                if ((w == Echoes.NO_GROUND || w == Echoes.TOO_LITTLE_FUEL || w == Echoes.TOO_MANY) && !Echoes.active(at.l, o.s)) a.summon(at.l, at.v, b, o.i); continue;
            }
            LOANS.remove(who); if (b != null && b.items[o.i] == o.s) b.rest[o.i] = o.dismissed || b.rest[o.i] && !Echoes.active(srv.overworld(), o.s);
            if (there && p.isAlive() && !p.hasDisconnected() && p.containerMenu == p.inventoryMenu) ShipMenu.open(p, at.v);
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { LOANS.clear(); }

    // ---------------------------------------------------------------- saving

    @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag a = new ListTag(); boards.forEach((id, b) -> {
            CompoundTag c = new CompoundTag(); c.putUUID("ship", id); c.putBoolean("repairs", b.repairs); ListTag n = new ListTag();
            for (int i = 0; i < MOST; i++) if (!b.items[i].isEmpty()) { CompoundTag q = new CompoundTag(); q.putInt("berth", i); q.put("item", b.items[i].save(r)); q.putUUID("by", b.by[i]); q.putString("name", b.name[i]); q.putBoolean("rest", b.rest[i]); n.add(q); }
            c.put("berths", n); a.add(c);
        }); t.put("ships", a);
        ListTag o = new ListTag(); owed.forEach((id, l) -> { CompoundTag c = new CompoundTag(); c.putUUID("to", id); ListTag n = new ListTag(); for (ItemStack s : l) n.add(s.save(r)); c.put("items", n); o.add(c); }); t.put("owed", o); return t;
    }
    private static Berths load(CompoundTag t, HolderLookup.Provider r) {
        Berths a = new Berths();
        for (Tag x : t.getList("ships", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x; Board b = a.board(c.getUUID("ship")); b.repairs = c.getBoolean("repairs");
            for (Tag y : c.getList("berths", Tag.TAG_COMPOUND)) { CompoundTag q = (CompoundTag) y; int i = q.getInt("berth"); if (i < 0 || i >= MOST) continue; b.items[i] = ItemStack.parseOptional(r, q.getCompound("item")); if (b.items[i].isEmpty()) continue; b.by[i] = q.getUUID("by"); b.name[i] = q.getString("name"); b.rest[i] = q.getBoolean("rest"); b.state[i] = OWNER_AWAY; }
        }
        for (Tag x : t.getList("owed", Tag.TAG_COMPOUND)) { CompoundTag c = (CompoundTag) x; List<ItemStack> l = new ArrayList<>(); for (Tag y : c.getList("items", Tag.TAG_COMPOUND)) { ItemStack s = ItemStack.parseOptional(r, (CompoundTag) y); if (!s.isEmpty()) l.add(s); } if (!l.isEmpty()) a.owed.put(c.getUUID("to"), l); }
        return a;
    }

    /** The berths of one ship as a menu shows them to one player. Whatever way a stack comes in or goes out, it passes through here. */
    record Rack(ServerLevel l, UUID ship, Player who) implements Container {
        private Berths a() { return of(l.getServer()); }
        @Override public int getContainerSize() { return MOST; }
        @Override public boolean isEmpty() { Board b = a().look(ship); return b == null || b.bare(); }
        @Override public ItemStack getItem(int i) { return a().in(ship, i); }
        @Override public ItemStack removeItem(int i, int n) { return n > 0 ? a().leave(l, ship, i) : ItemStack.EMPTY; }
        @Override public ItemStack removeItemNoUpdate(int i) { return a().leave(l, ship, i); }
        @Override public void setItem(int i, ItemStack s) { if (s == getItem(i) && !s.isEmpty()) return; a().leave(l, ship, i); if (!s.isEmpty()) a().arrive(l, ship, i, s, who); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public void setChanged() { a().setDirty(); }
        @Override public boolean stillValid(Player p) { return true; }
        @Override public void clearContent() {}
    }
}
