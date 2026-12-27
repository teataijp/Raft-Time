package com.raftime.endlessocean.test;

import com.raftime.endlessocean.isles.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.*;

/** The chart against that of 2.0.0-beta.5, and what the layouts make of it. Counts only, builds nothing. */
public final class PlaceTest {
    private PlaceTest() {}
    /** Census.fingerprint of Census.seed(0..19), made with the sources of 188dfbd. Never to be adjusted: a difference means that islands moved in every world. */
    private static final long[] BETA5 = {-2644689848745082311L,7261149323548637222L,-8471515117633164256L,5391326858073514416L,-6075648859454787688L,-3637239355262744940L,-2665295493669413008L,4035192087012972161L,4868254953239022261L,-7268392265571052939L,-7407600469000117616L,8690194567522572064L,2285321154675296835L,1647187552517022044L,-8950058757658153187L,6168507578252005924L,-195458521573975012L,-2028452503907284890L,-83957114623126236L,-1691546858308146195L};
    /** The same for the denser chart of 2.1, in one number. Free to change until 2.1 is out, never after. */
    private static final long BETA21 = 2286750088242573949L;
    private static int checks, failed;
    private static void check(String n, boolean ok, Object note) { checks++; if (!ok) failed++; System.out.println("[PLACETEST] " + (ok ? "ok   " : "FAIL ") + n + " - " + note); }

    @SubscribeEvent
    public static void go(ServerStartedEvent e) {
        try {
            StringBuilder off = new StringBuilder(); for (int s = 0; s < BETA5.length; s++) if (Census.fingerprint(new Atlas(Census.seed(s), Sea.OVERWORLD)) != BETA5[s]) off.append(s).append(' ');
            check("the chart for old worlds is that of beta 5 on 20 seeds", off.isEmpty(), off.isEmpty() ? "all alike" : "charts that differ: " + off);
            long now = 7; for (int s = 0; s < 20; s++) now = now * 31 + Census.fingerprint(new Atlas(Census.seed(s))); check("the chart for new worlds has not moved since 2.1", now == BETA21, now);
            int[] count = new int[5]; List<String> rehearsal = OldWorlds.mistakes(Sea.OVERWORLD, 12, count); rehearsal.addAll(OldWorlds.mistakes(com.raftime.endlessocean.nether.NetherIsles.SEA, 6, new int[5])); check("old worlds keep what was seen, on paper", rehearsal.isEmpty(), rehearsal + " " + Arrays.toString(count));
            long t = System.nanoTime(); Census.Count c = Census.count(20, 30000, Layouts.game()); long ms = (System.nanoTime() - t) / 1000000;
            check("one eligible place in twelve is a trial", c.places() >= 12000 && Math.abs(c.share() - 1 / 12.) < .006, String.format(Locale.ROOT, "%d trials on %d eligible of %d places = %.2f%%, %.1f us a place", c.trials(), c.eligible(), c.places(), 100 * c.share(), ms * 1000. / c.places()));
            System.out.println("[PLACETEST] not eligible " + c.barred()); System.out.println("[PLACETEST] classes " + c.kinds()); System.out.println("[PLACETEST] layouts " + c.layouts());
            check("shores keep their distance", c.least() >= 295, String.format(Locale.ROOT, "least %.0f, on average %.0f", c.least(), c.nearest()));
            Census.Count near = Census.count(200, 2600, Layouts.game()); check("a village lies within 1,500 blocks of the start on nearly every chart", near.first() >= 196, near.first() + " of 200; " + String.format(Locale.ROOT, "%.1f%% of all places have a village of their own", 100. * c.peopled() / c.places()));
            int least = Integer.MAX_VALUE, most = 0; for (Layout l : Layouts.game().all()) if (l.kind() == Layout.Kind.TRIAL) { int n = c.layouts().getOrDefault(String.format("%03d %s", l.no(), l.key()), 0); if (n == 0 && (l.gen() == 1 || !Layouts.game().keys().contains(l.key()))) continue; least = Math.min(least, n); most = Math.max(most, n); }
            check("no trial is much rarer than another", least > most * .7, least + " to " + most);
            List<String> wrong = SupportCases.mistakes(); check("the support audit tells right from wrong", wrong.isEmpty(), SupportCases.cases() + " scenes " + wrong);
            // the answer must not hang on who asks first
            Atlas a = new Atlas(Census.seed(3)), b = new Atlas(Census.seed(3)); List<Isle> x = new ArrayList<>(a.near(0, 0, 20000)); Collections.shuffle(x, new Random(5)); Map<String, String> m = new HashMap<>(); for (Isle i : x) m.put(i.id(), i.layout()); int d = 0; for (Isle i : b.near(0, 0, 20000)) if (!i.layout().equals(m.get(i.id()))) d++;
            check("layouts do not hang on the order of visits", d == 0, d + " of " + x.size() + " differ");
        } catch (Throwable x) { x.printStackTrace(); check("without an exception", false, x); }
        System.out.println("[PLACETEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
}
