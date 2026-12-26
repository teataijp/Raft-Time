package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Opens the chests of real islands the way players do. With Lootr installed every player must find their own full chest.
 * Enabled with -Dendlessocean.loottest=true; -Dendlessocean.loottest.islands=N sets how many islands are visited (nearest first).
 */
public final class LootTest {
    private static int checks, failed, tick; private static final List<Isle.Place> CHESTS = new ArrayList<>(); private static final Set<ChunkPos> HELD = new HashSet<>(); private static ServerPlayer one, two; private static final Map<String, BlockPos> REWARDS = new TreeMap<>(); private static final Map<String, Integer> SWAPPED = new TreeMap<>();
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[LOOTTEST] " + (ok ? "ok   " : "FAIL ") + n + (d.isEmpty() ? "" : ": " + d)); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); tick++;
        try {
            if (tick == 20) begin(s, l);
            if (tick > 20) REWARDS.forEach((n, b) -> { if (!SWAPPED.containsKey(n) && !BuiltInRegistries.BLOCK.getKey(l.getBlockState(b).getBlock()).getNamespace().equals("minecraft")) SWAPPED.put(n, tick - 20); });
            if (tick == 199) System.out.println("[LOOTTEST] ticks from a temple's win until Lootr had its chest: " + SWAPPED);
            // Lootr swaps chests a few ticks after their chunk is up
            if (tick == 200) { open(l); for (ChunkPos p : HELD) l.setChunkForced(p.x, p.z, false); System.out.println("[LOOTTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false); }
        } catch (Throwable t) { t.printStackTrace(); check("no exception", false, t.toString()); System.out.println("[LOOTTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false); }
    }

    /** Lootr swaps a chest once the chunks around it are up as well, as they are for a player who stands there. */
    private static void hold(ServerLevel l, ChunkPos k) { for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (HELD.add(new ChunkPos(k.x + x, k.z + z))) { l.setChunkForced(k.x + x, k.z + z, true); l.getChunk(k.x + x, k.z + z); } }
    private static void begin(MinecraftServer s, ServerLevel l) {
        Atlas a = Isles.of(l); List<Isle> isles = new ArrayList<>(a.near(0, 0, 7000).stream().filter(Isle::drawn).toList()); isles.sort(Comparator.comparingDouble(i -> Math.hypot(i.x, i.z)));
        Set<IsleType> seen = EnumSet.noneOf(IsleType.class); int left = Integer.getInteger("endlessocean.loottest.islands", 4);
        for (Isle i : isles) { if (left == 0) break; if (!seen.add(i.type())) continue; List<Isle.Place> c = i.places(Anchor.CHEST); if (c.isEmpty()) continue; left--; CHESTS.addAll(c); System.out.println("[LOOTTEST] " + i + " has " + c.size() + " chests"); }
        for (Isle.Place c : CHESTS) hold(l, new ChunkPos(c.pos()));
        for (String n : TempleTest.FINDS.keySet()) { // temples: won by order, the chest is what matters here
            Isle i = com.raftime.endlessocean.temple.Temples.nearest(l, BlockPos.ZERO, n); if (i == null) { check(n + " exists", false, ""); continue; } i.places(); BlockPos c = null; for (Isle.Place p : i.places()) if (p.arg().equals("reward") || p.arg().equals("temple:" + n.toLowerCase(Locale.ROOT))) c = p.pos(); if (c == null) { check(n + " has a reward", false, ""); continue; }
            ChunkPos k = new ChunkPos(c); hold(l, k); var t = com.raftime.endlessocean.temple.Temples.open(l, i); if (t != null) t.win(); REWARDS.put(n, c);
        }
        one = ShipTest.mock(s, "Looter1"); two = ShipTest.mock(s, "Looter2");
    }

    static List<ItemStack> look(ServerLevel l, ServerPlayer p, BlockPos b, boolean take) {
        p.teleportTo(l, b.getX() + .5, b.getY() + 1, b.getZ() + .5, 0, 0); p.setShiftKeyDown(false); p.gameMode.useItemOn(p, l, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false));
        if (p.containerMenu == p.inventoryMenu) return null; List<ItemStack> out = new ArrayList<>(); for (Slot q : p.containerMenu.slots) if (!(q.container instanceof Inventory) && q.hasItem()) { out.add(q.getItem().copy()); if (take) q.set(ItemStack.EMPTY); }
        p.closeContainer(); return out;
    }

    private static void open(ServerLevel l) {
        boolean lootr = ModList.get().isLoaded("lootr"); int shut = 0, bare = 0, shared = 0, back = 0; Map<String, Integer> blocks = new TreeMap<>(), kinds = new TreeMap<>(), items = new TreeMap<>(); StringBuilder odd = new StringBuilder();
        for (Isle.Place c : CHESTS) {
            BlockPos b = c.pos(); BlockEntity be = l.getBlockEntity(b); blocks.merge(BuiltInRegistries.BLOCK.getKey(l.getBlockState(b).getBlock()) + " / " + (be == null ? "no entity" : be.getClass().getSimpleName()), 1, Integer::sum); kinds.merge(c.arg(), 1, Integer::sum);
            List<ItemStack> first = look(l, one, b, true); if (first == null) { shut++; odd.append(' ').append(b.toShortString()).append(" above it ").append(l.getBlockState(b.above())); continue; } if (first.isEmpty()) bare++;
            for (ItemStack i : first) items.merge(BuiltInRegistries.ITEM.getKey(i.getItem()).toString(), i.getCount(), Integer::sum);
            List<ItemStack> second = look(l, two, b, false); if (lootr && !first.isEmpty() && (second == null || second.isEmpty())) shared++; List<ItemStack> again = look(l, one, b, false); if (again != null && !again.isEmpty()) back++;
        }
        REWARDS.forEach((n, b) -> { for (ServerPlayer p : List.of(one, two)) {
            List<ItemStack> in = look(l, p, b, p == one); Set<String> got = new TreeSet<>(); if (in != null) for (ItemStack i : in) { got.add(BuiltInRegistries.ITEM.getKey(i.getItem()).getPath()); var q = i.get(net.minecraft.core.component.DataComponents.ITEM_NAME); if (q != null && q.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents x && x.getKey().startsWith("endlessocean.legend.")) got.add(x.getKey().substring(20)); }
            if (p == one || lootr) check(n + " gives its finds to " + (p == one ? "the first" : "the second") + " player", got.containsAll(TempleTest.FINDS.get(n)), l.getBlockState(b).getBlock() + (in == null ? " stays shut" : " holds " + got));
        } });
        System.out.println("[LOOTTEST] Lootr " + (lootr ? "is here" : "is missing") + ", chests " + blocks + " kinds " + kinds); System.out.println("[LOOTTEST] found " + items);
        check("every chest opens", shut == 0 && !CHESTS.isEmpty(), shut + " of " + CHESTS.size() + " stay shut" + odd); check("chests hold something", bare == 0, bare + " empty"); if (lootr) { check("a second player finds a full chest of their own", shared == 0, shared + " were already emptied"); check("the first player's chest stays emptied", back == 0, back + " filled up again"); }
    }
}
