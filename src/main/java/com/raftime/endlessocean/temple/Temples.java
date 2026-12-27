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
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Wakes a temple when players come near, puts it to sleep when they leave, and remembers how far each one has been played. */
public final class Temples {
    private Temples() {}
    private static final int WAKE = 40, SLEEP = 90; private static final Map<String, Trial> AWAKE = new LinkedHashMap<>();

    public static final class Book extends SavedData {
        final Map<String, CompoundTag> pages = new HashMap<>();
        public static Book of(ServerLevel l) { return l.getDataStorage().computeIfAbsent(new Factory<>(Book::new, Book::load, null), "endlessocean_temples"); }
        static Book load(CompoundTag t, HolderLookup.Provider r) { Book b = new Book(); for (String k : t.getAllKeys()) b.pages.put(k, t.getCompound(k)); return b; }
        @Override public CompoundTag save(CompoundTag t, HolderLookup.Provider r) { pages.forEach((k, v) -> { if (!v.isEmpty()) t.put(k, v); }); return t; }
    }

    /** The trial of an island, woken if need be; null when it is no temple or not drawn yet. */
    @Nullable public static Trial open(ServerLevel l, Isle i) {
        Trial t = AWAKE.get(i.id()); if (t != null && t.l == l || !Trials.temple(i.type)) return t; List<Isle.Place> p = i.placesNow(); if (p == null) { i.prepare(); return null; }
        Book b = Book.of(l); t = Trials.of(l, i, p, b.pages.computeIfAbsent(i.id(), k -> new CompoundTag()), b::setDirty); t.restore(); AWAKE.put(i.id(), t); return t;
    }
    private static boolean near(Trial t, net.minecraft.world.entity.Entity e, double more) { return e.level() == t.l && Math.hypot(e.getX() - t.isle.x, e.getZ() - t.isle.z) < t.isle.radius + more; }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD) return; long now = l.getGameTime();
        if (now % 40 == 0) {
            AWAKE.values().removeIf(t -> l.players().stream().noneMatch(p -> near(t, p, SLEEP)));
            for (ServerPlayer p : l.players()) for (Isle i : Isles.near(l, p.blockPosition(), 240)) if (Trials.temple(i.type) && !AWAKE.containsKey(i.id()) && Math.hypot(p.getX() - i.x, p.getZ() - i.z) < i.radius + WAKE) open(l, i);
        }
        if (AWAKE.isEmpty()) return;
        for (Trial t : List.copyOf(AWAKE.values())) {
            List<ServerPlayer> n = new ArrayList<>(); for (ServerPlayer p : l.players()) if (!p.isSpectator() && p.isAlive() && near(t, p, WAKE)) n.add(p); if (n.isEmpty()) continue;
            try { t.tick(n, now); } catch (RuntimeException x) { Isles.LOG.error("[Temples] {} stopped", t.isle, x); AWAKE.remove(t.isle.id()); }
        }
    }
    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return; BlockPos b = e.getPos();
        for (Trial t : AWAKE.values()) if (near(t, p, WAKE) && t.use(p, b, e.getItemStack())) { e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); p.swing(InteractionHand.MAIN_HAND, true); return; }
    }
    /** An inscription comes back by itself, so breaking it gives nothing. */
    @SubscribeEvent public static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent e) { for (Trial t : AWAKE.values()) if (t.l == e.getLevel() && t.texts.owns(e.getPos(), e.getState())) { e.setCanceled(true); return; } }
    @SubscribeEvent public static void death(LivingDeathEvent e) { if (AWAKE.isEmpty() || !(e.getEntity().level() instanceof ServerLevel)) return; for (Trial t : List.copyOf(AWAKE.values())) if (e.getEntity().getTags().contains(t.mark())) t.slain(e.getEntity()); }
    @SubscribeEvent
    public static void fish(ItemFishedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return; for (Trial t : AWAKE.values()) if (near(t, p, WAKE)) { ItemStack k = t.fished(p); if (k.isEmpty()) continue; ItemEntity i = new ItemEntity(p.level(), p.getX(), p.getY() + .5, p.getZ(), k); i.setNoPickUpDelay(); p.level().addFreshEntity(i); t.tell(p, "caught"); }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e) { AWAKE.clear(); }

    // ------------------------------------------------------------ /temple, for testing and for lost server owners
    private interface Act { String on(ServerPlayer p, Trial t); }
    private static int here(CommandContext<CommandSourceStack> c, Act a) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException(); for (Trial t : AWAKE.values()) if (near(t, p, WAKE)) { String s = a.on(p, t); c.getSource().sendSuccess(() -> Component.literal(t.isle.type.title() + ": " + s), true); return 1; }
        c.getSource().sendFailure(Component.literal("No temple is awake here. /temple find <name> tells where the nearest one lies.")); return 0;
    }
    @Nullable public static Isle nearest(ServerLevel l, BlockPos from, String name) { for (Isle i : Isles.near(l, from, 9000)) if (Trials.temple(i.type) && i.type.name().equalsIgnoreCase(name)) return i; return null; }
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        var name = Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> { for (IsleType t : IsleType.values()) if (Trials.temple(t)) b.suggest(t.name().toLowerCase(Locale.ROOT)); return b.buildFuture(); });
        e.getDispatcher().register(Commands.literal("temple").requires(s -> s.hasPermission(2))
            .then(Commands.literal("state").executes(c -> here(c, (p, t) -> (t.won() ? "won, " : "") + t.state())))
            .then(Commands.literal("win").executes(c -> here(c, (p, t) -> { t.win(); return "won"; })))
            .then(Commands.literal("reset").executes(c -> here(c, (p, t) -> { t.reset(); AWAKE.remove(t.isle.id()); return "forgotten. Lamps go out; opened gates and placed chests stay as they are"; })))
            .then(Commands.literal("find").then(name.executes(c -> { ServerLevel l = c.getSource().getLevel(); Isle i = nearest(l, BlockPos.containing(c.getSource().getPosition()), StringArgumentType.getString(c, "name")); if (i == null) { c.getSource().sendFailure(Component.literal("None within 9,000 blocks.")); return 0; } c.getSource().sendSuccess(() -> Component.literal(i.type.title() + " lies at " + i.x + " " + i.z), false); return 1; })))
            .then(Commands.literal("go").then(Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> { for (IsleType t : IsleType.values()) if (Trials.temple(t)) b.suggest(t.name().toLowerCase(Locale.ROOT)); return b.buildFuture(); }).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException(); ServerLevel l = p.serverLevel(); Isle i = nearest(l, p.blockPosition(), StringArgumentType.getString(c, "name")); if (i == null) { c.getSource().sendFailure(Component.literal("None within 9,000 blocks.")); return 0; }
                BlockPos b = i.places(Anchor.LANDING).get(0).pos(); p.teleportTo(l, b.getX() + .5, b.getY() + .2, b.getZ() + .5, p.getYRot(), 0); return 1; }))));
    }
}
