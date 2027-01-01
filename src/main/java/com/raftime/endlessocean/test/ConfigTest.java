package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;

/**
 * Old config files (-Dendlessocean.configtest=old25, old40, new25, now25; each a start of its own): one as beta.1 wrote it, one with values somebody chose, one of 2.1.0-beta.2 with 25 set by hand
 * and the old share of sea serpents, and a file of today with both old numbers set by hand.
 */
public final class ConfigTest {
    private ConfigTest() {}
    private static final String HOW = System.getProperty("endlessocean.configtest", ""); private static boolean over; private static int checks, failed;
    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("endlessocean-common.toml"); }
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    /** Before the config is registered: the file as it would lie there. */
    public static void before() {
        try {
            String s = Files.exists(file()) ? Files.readString(file()) : "[upgrades]\n\tcalmSpeedPapers = 25\n\tspeedPaper = 0.03\n[creatures]\n\tseaSerpentShare = 0.5\n[navigation]\n\tanchorDropTicks = 30\n\tanchorRaiseTicks = 100\n"; boolean old = HOW.startsWith("old");
            s = s.replaceAll("calmSpeedPapers = \\d+", "calmSpeedPapers = " + HOW.substring(3)).replaceAll("speedPaper = [0-9.]+", "speedPaper = 0.03").replaceAll("seaSerpentShare = [0-9.]+", "seaSerpentShare = " + (HOW.equals("old40") ? "0.8" : "0.5")); s = s.replaceAll("anchorDropTicks = \\d+", "anchorDropTicks = " + (HOW.equals("old40") ? 20 : 30)).replaceAll("anchorRaiseTicks = \\d+", "anchorRaiseTicks = 100"); s = old ? s.replaceAll("(?m)^\\s*configVersion = .*$", "") : s.replaceAll("configVersion = \\d+", "configVersion = " + (HOW.startsWith("now") ? 3 : 2));
            Files.createDirectories(file().getParent()); Files.writeString(file(), s); System.out.println("[XTEST] note " + HOW + ": a file of " + s.length() + " letters, with a version " + s.contains("configVersion"));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) throws Exception {
        if (over) return; over = true; int now = EOConfig.SPEED_CALM.get(), want = HOW.equals("old25") ? EOConfig.SPEED_CALM.getDefault() : HOW.equals("old40") ? 40 : 25; String s = Files.readString(file());
        check(HOW + ": the papers that work", now == want, now + ", wanted " + want); check("the file says the same", s.contains("calmSpeedPapers = " + want) && s.contains("configVersion = 3"), "version 3 " + s.contains("configVersion = 3"));
        check("what else was chosen stays", Math.abs(EOConfig.SPEED_PAPER.get() - .03) < 1e-9 && s.contains("speedPaper = 0.03"), EOConfig.SPEED_PAPER.get() + ""); double share = EOConfig.SERPENTS.get(), fit = HOW.equals("old40") ? 0.8 : HOW.equals("now25") ? 0.5 : 0.2;
        check("the share of sea serpents", Math.abs(share - fit) < 1e-9 && s.contains("seaSerpentShare = " + fit), share + ", wanted " + fit); int drop = EOConfig.ANCHOR_DROP.get(), raise = EOConfig.ANCHOR_RAISE.get(), d = HOW.equals("old40") ? 20 : HOW.equals("now25") ? 30 : 5, r = HOW.equals("now25") ? 100 : 30;
        check("the times of the anchor", drop == d && raise == r && s.contains("anchorDropTicks = " + d) && s.contains("anchorRaiseTicks = " + r), drop + " and " + raise + ", wanted " + d + " and " + r); if (HOW.equals("now25")) Files.delete(file());
        System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
}
