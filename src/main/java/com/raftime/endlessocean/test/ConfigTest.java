package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.*;

/**
 * Old config files (-Dendlessocean.configtest=old25, old40, new25; each a start of its own): one as beta.1 wrote it, one with a value somebody chose, and a file of today with 25 set by hand.
 */
public final class ConfigTest {
    private ConfigTest() {}
    private static final String HOW = System.getProperty("endlessocean.configtest", ""); private static boolean over; private static int checks, failed;
    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("endlessocean-common.toml"); }
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    /** Before the config is registered: the file as it would lie there. */
    public static void before() {
        try {
            String s = Files.exists(file()) ? Files.readString(file()) : "[upgrades]\n\tcalmSpeedPapers = 25\n\tspeedPaper = 0.03\n"; boolean old = HOW.startsWith("old");
            s = s.replaceAll("calmSpeedPapers = \\d+", "calmSpeedPapers = " + HOW.substring(3)).replaceAll("speedPaper = [0-9.]+", "speedPaper = 0.03"); s = old ? s.replaceAll("(?m)^\\s*configVersion = .*$", "") : s.replaceAll("configVersion = \\d+", "configVersion = 2");
            Files.createDirectories(file().getParent()); Files.writeString(file(), s); System.out.println("[XTEST] note " + HOW + ": a file of " + s.length() + " letters, with a version " + s.contains("configVersion"));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) throws Exception {
        if (over) return; over = true; int now = EOConfig.SPEED_CALM.get(), want = HOW.equals("old25") ? EOConfig.SPEED_CALM.getDefault() : HOW.equals("old40") ? 40 : 25; String s = Files.readString(file());
        check(HOW + ": the papers that work", now == want, now + ", wanted " + want); check("the file says the same", s.contains("calmSpeedPapers = " + want) && s.contains("configVersion = 2"), "version 2 " + s.contains("configVersion = 2"));
        check("what else was chosen stays", Math.abs(EOConfig.SPEED_PAPER.get() - .03) < 1e-9 && s.contains("speedPaper = 0.03"), EOConfig.SPEED_PAPER.get() + ""); if (HOW.equals("new25")) Files.delete(file());
        System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
    }
}
