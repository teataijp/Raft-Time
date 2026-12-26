package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.IslePlacer;
import com.raftime.endlessocean.temple.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/** Trials as players meet them, with real (mock) players, and 10,000 openings of every trial's chest. Enabled with -Dendlessocean.trialtest=true. */
public final class TrialTest {
    private static int checks, failed, tick; private static final int ROLLS = Integer.getInteger("endlessocean.trialtest.rolls", 10000);
    private static void check(String n, boolean ok, Object d) { checks++; if (!ok) failed++; System.out.println("[TRIALTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void end(MinecraftServer s) { System.out.println("[TRIALTEST] DONE " + checks + " checks, " + failed + " failed"); s.halt(false); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer(); ServerLevel l = s.overworld(); tick++;
        try { if (tick <= 20) return; int k = tick - 21; if (k < Temples.KEYS.size()) { rolls(l, Temples.KEYS.get(k)); return; } end(s); }
        catch (Throwable t) { t.printStackTrace(); check("no exception", false, t); end(s); }
    }

    /** One sure piece every time, a legendary about once in ten, never two, whatever the other mods of the pack do to our chests. */
    private static void rolls(ServerLevel l, String key) {
        long t0 = System.nanoTime(); String n = key.toUpperCase(Locale.ROOT); LootTable t = l.getServer().reloadableRegistries().getLootTable(IslePlacer.loot("temple:" + key)); int legends = 0, bad = 0, extra = 0; String why = ""; Map<String, Integer> which = new TreeMap<>();
        LootParams p = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, BlockPos.ZERO.getCenter()).create(LootContextParamSets.CHEST);
        for (int i = 0; i < ROLLS; i++) {
            List<ItemStack> in = t.getRandomItems(p); String w = TempleTest.wrong(n, in); if (w != null) { bad++; why = w + " in " + in; } int gear = 0;
            for (ItemStack s : in) { String g = TempleTest.legend(s); if (g != null) { legends++; which.merge(g, 1, Integer::sum); } else if (s.isDamageableItem() && s.isEnchanted()) gear++; } if (gear > 1) extra++;
        }
        double part = 100.0 * legends / ROLLS; check(n + " pays right in every one of " + ROLLS + " openings", bad == 0, bad == 0 ? extra + " with more gear of other mods" : bad + " wrong, the last " + why); check(n + " gives a legendary about once in ten", part > 9 && part < 11 && which.size() == 2, String.format(Locale.ROOT, "%.2f%% %s, %d ms", part, which, (System.nanoTime() - t0) / 1000000));
    }
}
