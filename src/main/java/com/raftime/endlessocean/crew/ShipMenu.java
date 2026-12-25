package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.EndlessOcean;
import com.raftime.endlessocean.block.SailBlockEntity;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.*;
import java.util.function.Supplier;

/** The ship's menu: what state she is in, a berth for every summoner, and one place for what is fitted to her hull. */
public final class ShipMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(Registries.MENU, EndlessOcean.ID);
    public static final Supplier<MenuType<ShipMenu>> TYPE = TYPES.register("ship", () -> IMenuTypeExtension.create((id, inv, b) -> new ShipMenu(id, inv, null, null, b.readBoolean())));
    static final int WIDE = 236, HIGH = 224, HULL_X = 13, HULL_Y = 110, CREW_X = 122, CREW_Y = 36, STEP = 26, BAG_X = 38, BAG_Y = 142;
    /** Buttons: from 100 on send the Echo of a berth back to its owner, from 200 on open its window. */
    static final int BACK = 100, SHOW = 200;

    private final ServerLevel l; private final Vessel v; private final Player who;
    /** Whether Echo Warrior is there, without which there are no berths; and how many slots come before the player's own. */
    final boolean crewed; final int own; private int late; private CrewNet.Book sent;
    /** Client: the latest word on the ship. */
    CrewNet.Book book;

    private ShipMenu(int id, Inventory inv, ServerLevel l, Vessel v, boolean crewed) {
        super(TYPE.get(), id); this.l = l; this.v = v; this.who = inv.player; this.crewed = crewed; boolean here = v != null;
        addSlot(new Slot(here ? Fittings.slot(l, v) : new SimpleContainer(1), 0, HULL_X, HULL_Y) {
            @Override public boolean mayPlace(ItemStack s) { return Fittings.accepts(s) && mine(); }
            @Override public boolean mayPickup(Player p) { return mine(); }
            @Override public int getMaxStackSize() { return 1; }
        });
        if (crewed) { Container c = here ? new Berths.Rack(l, v.id, who) : new SimpleContainer(Berths.MOST); for (int i = 0; i < Berths.MOST; i++) addSlot(new Place(c, i)); }
        own = slots.size();
        for (int y = 0; y < 3; y++) for (int x = 0; x < 9; x++) addSlot(new Slot(inv, 9 + y * 9 + x, BAG_X + x * 18, BAG_Y + y * 18)); for (int x = 0; x < 9; x++) addSlot(new Slot(inv, x, BAG_X + x * 18, BAG_Y + 58));
    }
    private boolean mine() { return v != null ? Diplomacy.owns(v, who.getUUID()) : book != null && book.mine(); }

    /** A berth. Only the ship's people may fill it, and only the Echo's own master takes the summoner out by hand. */
    final class Place extends Slot {
        final int i;
        Place(Container c, int i) { super(c, i, CREW_X + i % 4 * STEP, CREW_Y + i / 4 * STEP); this.i = i; }
        @Override public boolean mayPlace(ItemStack s) { return Echoes.summoner(s) && mine() && i < room(); }
        @Override public boolean mayPickup(Player p) { if (v == null) return book != null && i < book.berths().size() && book.berths().get(i).yours(); Berths.Board b = Berths.of(l.getServer()).look(v.id); return b != null && p.getUUID().equals(b.by[i]); }
        @Override public int getMaxStackSize() { return 1; }
    }
    /** Berths that take a summoner; the ones after them are locked or belong to somebody who signed on alone. */
    int room() { return v != null ? Berths.open(l, v, Berths.of(l.getServer()).look(v.id)) : book == null ? 0 : book.figures()[8] - book.guests().size(); }

    // ---------------------------------------------------------------- server

    public static void open(ServerPlayer p, Vessel v) {
        boolean crewed = Echoes.present(); ServerLevel l = p.serverLevel(); p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ShipMenu(id, inv, l, v, crewed), Component.translatable("endlessocean.menu.title")), b -> b.writeBoolean(crewed));
        if (p.containerMenu instanceof ShipMenu m) m.tell();
    }
    /** On the ship or right beside her. */
    static boolean near(ServerLevel l, Vessel v, ServerPlayer p) {
        var s = v.sub(l); if (s == null || p.level() != l) return false; var b = s.boundingBox();
        return p.getX() > b.minX() - 4 && p.getX() < b.maxX() + 4 && p.getY() > b.minY() - 4 && p.getY() < b.maxY() + 6 && p.getZ() > b.minZ() - 4 && p.getZ() < b.maxZ() + 4;
    }
    @Override public boolean stillValid(Player p) {
        if (v == null) return true; if (!p.isAlive() || Fleet.of(l).get(v.id) != v || v.sinking || !Diplomacy.maySteer(v, p)) return false;
        if (near(l, v, (ServerPlayer) p)) late = 0; else late++; return late < 20;
    }
    @Override public void broadcastChanges() { super.broadcastChanges(); if (v != null && l.getGameTime() % 10 == 0) tell(); }
    private void tell() { if (!(who instanceof ServerPlayer p)) return; CrewNet.Book b = book(); if (!b.like(sent)) { sent = b; PacketDistributor.sendToPlayer(p, b); } }

    public CrewNet.Book book() {
        var s = v.sub(l); Berths.Board b = Berths.of(l.getServer()).look(v.id); int blocks = s == null ? 0 : Ships.profile(s).blocks, set = 0, worn = 0; double bad = v.holes.size();
        for (long k : v.damage.keySet()) { BlockState q = l.getBlockState(BlockPos.of(k)); if (q.isAir()) continue; worn++; bad += Math.min(1, v.damage.get(k) / ShipDurability.maxHp(v, q)); }
        for (BlockPos p : v.sails) if (l.getBlockEntity(p) instanceof SailBlockEntity x && x.isOpen()) set++;
        int whole = bad <= 0 ? 100 : Math.max(0, Math.min(99, (int) Math.floor(100 - 100 * bad / Math.max(1, blocks)))), most = Math.min(Berths.MOST, Crews.berths(l, v)); List<CrewNet.Berth> out = new ArrayList<>(); int[] needs = new int[Berths.MOST];
        for (int i = 0; i < Berths.MOST; i++) { needs[i] = needs(i + 1); out.add(b == null || b.items[i].isEmpty() ? new CrewNet.Berth(0, 0, "", false) : new CrewNet.Berth(b.state[i], b.wait[i], b.name[i], who.getUUID().equals(b.by[i]))); }
        return new CrewNet.Book(containerId, v.name, Diplomacy.owns(v, who.getUUID()), b != null && b.repairs, (float) (Math.round(v.speed() * 10) / 10.0), new int[]{blocks, (int) Math.round(v.mass()), whole, worn, v.holes.size(), (int) Math.round(v.flooded() * 100), set, v.sails.size(), most}, needs, out, Berths.guests(v.id, b).stream().limit(Berths.MOST).map(h -> h.mob.getDisplayName()).toList());
    }
    /** Blocks a ship needs for so many berths, or 0 when none is ever that large. The other way round of Crews.berths. */
    static int needs(int n) { int min = CrewConfig.BERTHS_MIN.get(), max = Math.max(min, CrewConfig.BERTHS_MAX.get()); if (n > max) return 0; if (n <= min) return 1; double q = (n - min) / ((max - min) * 0.0382); return (int) Math.ceil(9 + q * q); }

    @Override public boolean clickMenuButton(Player p, int id) {
        if (v == null || !(p instanceof ServerPlayer q) || !stillValid(p)) return false; Berths a = Berths.of(l.getServer());
        if (id >= SHOW && id < SHOW + Berths.MOST) return getCarried().isEmpty() && Berths.show(q, v, id - SHOW);
        if (id >= BACK && id < BACK + Berths.MOST && mine()) { a.giveBack(l, v.id, id - BACK); return true; } return false;
    }
    /** Says plainly why a berth takes nothing, or not this. */
    @Override public void clicked(int n, int button, ClickType t, Player p) {
        if (crewed && v != null && p instanceof ServerPlayer q && n >= 0 && n < slots.size()) {
            ItemStack in = slots.get(n) instanceof Place ? getCarried() : t == ClickType.QUICK_MOVE && n >= own ? slots.get(n).getItem() : ItemStack.EMPTY;
            if (Echoes.relicAlone(in)) q.displayClientMessage(Component.translatable("endlessocean.berth.relic_alone"), false);
            else if (Echoes.summoner(in) && (n < own ? ((Place) slots.get(n)).i >= room() : berthFree() < 0)) q.displayClientMessage(Component.translatable("endlessocean.berth.full", Math.min(Berths.MOST, Crews.berths(l, v))), false);
        }
        super.clicked(n, button, t, p);
    }
    private int berthFree() { for (int i = 0; i < room(); i++) if (Berths.of(l.getServer()).in(v.id, i).isEmpty()) return i; return -1; }
    @Override public ItemStack quickMoveStack(Player p, int n) {
        Slot s = slots.get(n); if (!s.hasItem() || !s.mayPickup(p)) return ItemStack.EMPTY; ItemStack in = s.getItem(), was = in.copy();
        if (n < own) {
            // the stack itself changes when its Echo goes home, so it leaves its place first and is moved as a whole
            if (p.getInventory().getFreeSlot() < 0) return ItemStack.EMPTY; ItemStack out = s.remove(1); if (!p.getInventory().add(out)) p.drop(out, false); s.setChanged(); return ItemStack.EMPTY;
        }
        if (Fittings.accepts(in) ? !moveItemStackTo(in, 0, 1, false) : crewed && Echoes.summoner(in) ? !moveItemStackTo(in, 1, own, false) : n < own + 27 ? !moveItemStackTo(in, own + 27, own + 36, false) : !moveItemStackTo(in, own, own + 27, false)) return ItemStack.EMPTY;
        if (in.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged(); return in.getCount() == was.getCount() ? ItemStack.EMPTY : was;
    }
}
