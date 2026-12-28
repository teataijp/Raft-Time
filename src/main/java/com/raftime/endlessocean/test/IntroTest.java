package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.net.IntroNet;
import com.raftime.endlessocean.session.Intro;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** -Dendlessocean.introtest=true: who gets the opening film, that nothing happens to them meanwhile, and that it always ends. The film itself is seen by the client runs. */
public final class IntroTest {
    private IntroTest() {}
    private record Step(double after, Runnable what) {}
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static long due; private static int checks, failed; private static final Map<String, ServerPlayer> P = new HashMap<>(); private static Zombie z; private static double x;
    private static void check(String n, boolean ok, Object d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(double after, Runnable r) { STEPS.add(new Step(after, r)); }
    private static ServerPlayer join(String n) { ServerPlayer p = ShipTest.mock(srv, n); p.setInvulnerable(false); P.put(n, p); return p; }
    private static void leave(String n) { srv.getPlayerList().remove(P.remove(n)); }
    private static ServerPlayer p(String n) { return P.get(n); } private static boolean on(String n) { return Intro.watching(p(n)); } private static boolean owed(String n) { return Intro.Owed.of(srv).who.containsKey(UUID.nameUUIDFromBytes(n.getBytes())); }
    private static boolean hurt(String n) { ServerPlayer p = p(n); p.setHealth(20); p.invulnerableTime = 0; p.hurt(p.damageSources().generic(), 4); return p.getHealth() < 20; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (srv == null) { srv = e.getServer(); plan(); due = System.nanoTime() + 3_000_000_000L; return; }
        while (!STEPS.isEmpty() && System.nanoTime() - due >= 0) { Step s = STEPS.poll(); try { s.what.run(); } catch (Throwable t) { check("a step", false, t); t.printStackTrace(); } Step n = STEPS.peek(); if (n == null) { System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); return; } due = System.nanoTime() + (long) (n.after * 1e9); if (n.after > 0) return; }
    }
    private static void control(int n) { if (hurt("IntroK")) check("an ordinary player can be hurt by now", true, 5 + n + " s after joining"); else if (n >= 60) check("an ordinary player can be hurt by now", false, "not in " + n + " s"); else STEPS.addFirst(new Step(1, () -> control(n + 1))); }
    private static void plan() {
        step(0, () -> { EOConfig.INTRO_FILM.set(false); join("IntroK"); EOConfig.INTRO_FILM.set(true); ServerPlayer a = join("IntroA"); check("first join gets the film", on("IntroA") && owed("IntroA"), "watching " + on("IntroA") + ", kept as unseen " + owed("IntroA")); a.setAirSupply(-15); a.igniteForSeconds(9); a.getFoodData().setFoodLevel(3); x = a.getX(); a.setPos(x + 2, a.getY(), a.getZ());
            z = EntityType.ZOMBIE.create(srv.overworld()); z.setPos(a.getX() + 3, a.getY(), a.getZ()); srv.overworld().addFreshEntity(z); z.setTarget(a); });
        // the game itself spares everybody for their first sixty ticks: a blow proves something once it hurts an ordinary player who came just before
        step(5, () -> control(0));
        step(0, () -> { ServerPlayer a = p("IntroA"); check("nobody hurts them", !hurt("IntroA"), a.getHealth()); check("no drowning, burning or hunger", a.getAirSupply() == a.getMaxAirSupply() && !a.isOnFire() && a.getFoodData().getFoodLevel() == 20, "air " + a.getAirSupply() + ", fire " + a.isOnFire() + ", food " + a.getFoodData().getFoodLevel()); check("they stay where they are", Math.abs(a.getX() - x) < .3, a.getX() - x);
            check("no monster picks them", z.getTarget() != a, z.getTarget()); z.setHealth(20); a.attack(z); check("and they hurt nobody", z.getHealth() == 20, z.getHealth()); Intro.said(a, IntroNet.Said.RUNS); Intro.said(a, IntroNet.Said.ENDED); check("seen once it has ended, still safe until the world is in sight", !owed("IntroA") && on("IntroA") && !hurt("IntroA"), "unseen " + owed("IntroA")); Intro.said(a, IntroNet.Said.DONE); check("then everything is as usual", !on("IntroA") && hurt("IntroA"), a.getHealth()); leave("IntroA"); leave("IntroK"); });
        step(1, () -> { join("IntroA"); check("not at the second join", !on("IntroA"), ""); leave("IntroA"); join("IntroB"); Intro.said(p("IntroB"), IntroNet.Said.RUNS); });
        step(1, () -> { boolean was = on("IntroB"); leave("IntroB"); check("nothing is left of somebody who drops out", !srv.getPlayerList().getPlayers().stream().anyMatch(Intro::watching), ""); join("IntroB"); check("dropped out in the middle: again at the next join", was && on("IntroB") && owed("IntroB"), "watching " + on("IntroB")); Intro.said(p("IntroB"), IntroNet.Said.DONE); check("a game that cannot or may not show it answers at once", !on("IntroB") && !owed("IntroB"), ""); leave("IntroB"); });
        // a player of an older version of the mod: in this world before there was a film
        step(1, () -> { EOConfig.INTRO_FILM.set(false); join("IntroC"); check("a server can switch it off", !on("IntroC") && !owed("IntroC"), ""); });
        step(1, () -> { leave("IntroC"); EOConfig.INTRO_FILM.set(true); join("IntroC"); check("who has played here before is not taken for new", !on("IntroC"), "minutes played " + p("IntroC").getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME))); leave("IntroC"); System.setProperty("endlessocean.intro", "false"); join("IntroD"); check("off with -Dendlessocean.intro=false", !on("IntroD") && !owed("IntroD"), ""); leave("IntroD"); System.clearProperty("endlessocean.intro"); });
        step(1, () -> { Intro.READY = 8; join("IntroE"); });
        step(4, () -> check("waits for a slow game", on("IntroE"), ""));
        step(6, () -> { check("but not for ever", !on("IntroE") && hurt("IntroE") && owed("IntroE"), "watching " + on("IntroE") + ", kept as unseen " + owed("IntroE")); leave("IntroE"); Intro.READY = 150; Intro.FILM = 8; join("IntroF"); Intro.said(p("IntroF"), IntroNet.Said.RUNS); Intro.said(p("IntroF"), IntroNet.Said.RUNS); });
        step(4, () -> { check("the film may take its time", on("IntroF"), ""); Intro.said(p("IntroF"), IntroNet.Said.RUNS); });
        step(6, () -> { check("the film's time is up whatever the game reports", !on("IntroF") && hurt("IntroF"), on("IntroF")); leave("IntroF"); for (int i = 0; i < 6; i++) { join("IntroG"); boolean o = on("IntroG"); if (i < 5 && !o) check("tries", false, i); leave("IntroG"); } join("IntroG"); check("given up after six tries", !on("IntroG") && !owed("IntroG"), ""); });
        step(1, () -> { Intro.FILM = 111.7; srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "raft intro IntroG"); check("an operator can show it again", on("IntroG") && !owed("IntroG"), on("IntroG")); srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "kill IntroG"); check("/kill still works", !p("IntroG").isAlive(), p("IntroG").getHealth()); leave("IntroG"); });
    }
}
