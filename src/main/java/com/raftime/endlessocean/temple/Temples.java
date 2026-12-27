package com.raftime.endlessocean.temple;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.raftime.endlessocean.isles.*;
import com.raftime.endlessocean.isles.build.Anchor;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Wakes a temple when players come near, puts it to sleep when they leave, and remembers how far each one has been played. */
public final class Temples {
    private Temples() {}
    private static final int WAKE = 40, SLEEP = 90; private static final Map<String, Trial> AWAKE = new LinkedHashMap<>();
    public static final List<String> KEYS = List.of("heart_of_the_tide", "stormspire", "drowned_foundry", "divers_well", "causeway", "reef_vault", "broadside_bastion", "prism_chapel", "sowers_stair", "salt_weighhouse", "moth_archive", "bellows_of_the_sun");

    public static final class Book extends SavedData {
        public final Map<String, CompoundTag> pages = new HashMap<>();
        public static Book of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(Book::new, Book::load, null), "endlessocean_temples"); }
        static Book load(CompoundTag t, HolderLookup.Provider r) { Book b = new Book(); for (String k : t.getAllKeys()) b.pages.put(k, t.getCompound(k)); return b; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { pages.forEach((k, v) -> { if (!v.isEmpty()) t.put(k, v); }); return t; }
    }

    /** Places that are not on the chart: test worlds put them here. */
    private static final Map<String, Site> EXTRA = new LinkedHashMap<>();
    public static void put(Site s) { EXTRA.put(s.id(), s); }

    /** The trial of an island, woken if need be; null when it has none or is not drawn yet. */
    @Nullable public static Trial open(ServerLevel l, Isle i) { Trial t = AWAKE.get(i.id()); if (t != null && t.l == l || Site.key(i) == null) return t; Site q = Site.of(i); if (q == null) { i.prepare(); return null; } return open(l, q); }
    public static Trial open(ServerLevel l, Site q) {
        Trial t = AWAKE.get(q.id()); if (t != null && t.l == l) return t; Book b = Book.of(l); t = Trials.of(l, q, b.pages.computeIfAbsent(q.id(), k -> new CompoundTag()), b::setDirty); t.restore(); AWAKE.put(q.id(), t); return t;
    }
    /** Forgets what is awake, as a restart does; what counts is on the books. */
    public static void rest() { for (Trial t : AWAKE.values()) t.sleep(); AWAKE.clear(); }
    private static boolean near(Trial t, net.minecraft.world.entity.Entity e, double more) { return e.level() == t.l && Math.hypot(e.getX() - t.site.x(), e.getZ() - t.site.z()) < t.site.radius() + more; }

    /** Asks for the chunks a sleeping trial has parts in; runs out by itself. */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> PARTS = net.minecraft.server.level.TicketType.create("endlessocean_trial", Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 200);
    /**
     * Whether a trial can work: the island is drawn and every chunk with a working part of it is loaded. An island is wider than most players see, so those chunks are asked for, again and again
     * while somebody is there, and come on the game's own threads; the server thread never waits for them. Landings, secret chests, view points and signs may lie far off and are not waited for.
     */
    private static boolean there(ServerLevel l, Isle i) {
        List<Isle.Place> q = i.placesNow(); if (q == null) { i.prepare(); return false; } boolean all = true; Set<net.minecraft.world.level.ChunkPos> seen = new HashSet<>();
        for (Isle.Place p : q) if (p.kind().equals(Anchor.HOOK) && !p.arg().startsWith("sign:")) { net.minecraft.world.level.ChunkPos c = new net.minecraft.world.level.ChunkPos(p.pos()); if (!seen.add(c)) continue; all &= l.isLoaded(p.pos()); l.getChunkSource().addRegionTicket(PARTS, c, 1, c); }
        return all;
    }
    /** Trials of islands whose parts were all loaded when last asked. */ private static final Set<String> READY = new HashSet<>();
    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD) return; long now = l.getGameTime();
        if (now % 40 == 0) {
            AWAKE.values().removeIf(t -> { if (l.players().stream().anyMatch(p -> near(t, p, SLEEP))) return false; t.sleep(); return true; });
            for (ServerPlayer p : l.players()) for (Isle i : Isles.near(l, p.blockPosition(), 240)) if (Site.key(i) != null && Math.hypot(p.getX() - i.x, p.getZ() - i.z) < i.radius() + WAKE) { if (!there(l, i)) READY.remove(i.id()); else { READY.add(i.id()); if (!AWAKE.containsKey(i.id())) open(l, i); } }
            for (Site q : EXTRA.values()) if (!AWAKE.containsKey(q.id())) for (ServerPlayer p : l.players()) if (Math.hypot(p.getX() - q.x(), p.getZ() - q.z()) < q.radius() + WAKE) { open(l, q); break; }
        }
        if (AWAKE.isEmpty()) return;
        for (Trial t : List.copyOf(AWAKE.values())) {
            List<ServerPlayer> n = new ArrayList<>(); for (ServerPlayer p : l.players()) if (!p.isSpectator() && p.isAlive() && near(t, p, WAKE)) n.add(p); if (n.isEmpty() || !EXTRA.containsKey(t.site.id()) && !READY.contains(t.site.id())) continue;
            try { t.tick(n, now); } catch (RuntimeException x) { Isles.LOG.error("[Temples] {} stopped", t.site, x); AWAKE.remove(t.site.id()); }
        }
    }
    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return; BlockPos b = e.getPos();
        if (p instanceof FakePlayer || !p.canInteractWithBlock(b, 1)) return; // machines and far-off clicks prove nothing
        for (Trial t : AWAKE.values()) if (near(t, p, WAKE) && t.use(p, b, e.getItemStack())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); p.swing(InteractionHand.MAIN_HAND, true); return; }
    }
    /** Parts of a trial and its chest can be broken like anything else, but they yield nothing: they cost nothing to repair either. */
    @SubscribeEvent public static void drops(BlockDropsEvent e) { for (Trial t : AWAKE.values()) if (t.l == e.getLevel() && t.owns(e.getPos(), e.getState())) { e.getDrops().clear(); e.setDroppedExperience(0); return; } }
    @SubscribeEvent public static void death(LivingDeathEvent e) { if (AWAKE.isEmpty() || !(e.getEntity().level() instanceof ServerLevel)) return; for (Trial t : List.copyOf(AWAKE.values())) if (e.getEntity().getTags().contains(t.mark())) t.slain(e.getEntity()); }
    @SubscribeEvent
    public static void fish(ItemFishedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return; for (Trial t : AWAKE.values()) if (near(t, p, WAKE)) { ItemStack k = t.fished(p); if (k.isEmpty()) continue; ItemEntity i = new ItemEntity(p.level(), p.getX(), p.getY() + .5, p.getZ(), k); i.setNoPickUpDelay(); p.level().addFreshEntity(i); t.tell(p, "caught"); }
    }
    /** An arrow in a vane counts for the player who shot it; one from a machine does not. */
    @SubscribeEvent
    public static void impact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof net.minecraft.world.entity.projectile.AbstractArrow a) || !(a.level() instanceof ServerLevel) || !(e.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult h)) return; if (Vanes.loan(a.getPickupItemStackOrigin())) a.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        if (!a.addTag("eo_spent")) return; // it hit something before: an arrow stuck in a shutter does not strike when the shutter opens
        if (!(a.getOwner() instanceof ServerPlayer p) || p instanceof FakePlayer) return; for (Trial t : List.copyOf(AWAKE.values())) if (t instanceof Vanes v && near(t, p, WAKE)) v.struck(p, a, h.getBlockPos());
    }
    /** What a trial lends does not lie about: thrown away, dropped in death or spilled from a chest, it is gone. */
    @SubscribeEvent public static void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) { if (!e.getLevel().isClientSide() && e.getEntity() instanceof ItemEntity i && Vanes.loan(i.getItem())) e.setCanceled(true); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) Vanes.back(p); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { AWAKE.clear(); EXTRA.clear(); }

    // ------------------------------------------------------------ /temple, for testing and for lost server owners
    private interface Act { String on(ServerPlayer p, Trial t); }
    private static int here(CommandContext<CommandSourceStack> c, Act a) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException(); for (Trial t : AWAKE.values()) if (near(t, p, WAKE)) { String s = a.on(p, t); c.getSource().sendSuccess(() -> Component.literal(t.site.title() + ": " + s), true); return 1; }
        c.getSource().sendFailure(Component.literal("No temple is awake here. /temple find <name> tells where the nearest one lies.")); return 0;
    }
    @Nullable public static Isle nearest(ServerLevel l, BlockPos from, String name) { for (int far : new int[]{10000, 24000}) for (Isle i : Isles.near(l, from, far)) if (name.equalsIgnoreCase(Site.key(i))) return i; return null; } // of twelve kinds the nearest of one lies about 6,500 blocks away, on 40 charts never beyond 21,200
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        var name = Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> { for (String t : KEYS) b.suggest(t); return b.buildFuture(); });
        e.getDispatcher().register(Commands.literal("temple").requires(s -> s.hasPermission(2))
            .then(Commands.literal("state").executes(c -> here(c, (p, t) -> (t.won() ? "won, " : "") + t.state() + ", " + t.payout())))
            .then(Commands.literal("win").executes(c -> here(c, (p, t) -> { t.win(); return "won"; })))
            .then(Commands.literal("reset").executes(c -> here(c, (p, t) -> { t.sleep(); t.reward.clear(); t.reset(); AWAKE.remove(t.site.id()); return "forgotten. Lamps go out; opened gates and placed chests stay as they are"; })))
            .then(Commands.literal("find").then(name.executes(c -> { ServerLevel l = c.getSource().getLevel(); Isle i = nearest(l, BlockPos.containing(c.getSource().getPosition()), StringArgumentType.getString(c, "name")); if (i == null) { c.getSource().sendFailure(Component.literal("None within 24,000 blocks.")); return 0; } c.getSource().sendSuccess(() -> Component.literal(i.plan().title() + " lies at " + i.x + " " + i.z), false); return 1; })))
            .then(Commands.literal("go").then(Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> { for (String t : KEYS) b.suggest(t); return b.buildFuture(); }).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException(); ServerLevel l = p.serverLevel(); Isle i = nearest(l, p.blockPosition(), StringArgumentType.getString(c, "name")); if (i == null) { c.getSource().sendFailure(Component.literal("None within 24,000 blocks.")); return 0; }
                BlockPos b = i.places(Anchor.LANDING).get(0).pos(); p.teleportTo(l, b.getX() + .5, b.getY() + .2, b.getZ() + .5, p.getYRot(), 0); return 1; }))));
    }
}
