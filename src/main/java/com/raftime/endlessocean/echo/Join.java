package com.raftime.endlessocean.echo;

import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.*;
import org.objectweb.asm.tree.*;
import org.slf4j.*;
import org.spongepowered.asm.mixin.extensibility.*;

import java.util.*;

/**
 * Whether our people can live in the Echo Warrior mod that is installed. The mixins into it are only applied to versions they were written
 * for, and afterwards it is counted whether each of them found its place. If one did not, all sixty sleep: relics and Echoes stay in the
 * world with everything they carry, do nothing, and wake up with a version that fits.
 */
public final class Join implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("EndlessOcean/Echoes");
    private static final String MOD = "echo_warrior", P = "com.yuriscat.echowarrior.";
    /** What each mixin must have changed: class, methods, and how many calls of ours lie in each of them now. */
    private record Need(String target, boolean client, String... methods) {}
    private static final Map<String, Need> NEEDS = new LinkedHashMap<>(); static {
        NEEDS.put("HeroMixin", new Need("compat.EchoHeroType1211", false, "<clinit>"));
        NEEDS.put("BindingMixin", new Need("compat.binding.EchoBindingSystem1211", false, "createHero"));
        NEEDS.put("RelicMixin", new Need("compat.item.EchoRelicState1211", false, "activeSkillCharges", "activeSkillMaximumCharges", "activeSkillChargeProgress"));
        NEEDS.put("TunerMixin", new Need("config.TunerConfig", false, "value"));
        NEEDS.put("PreviewMixin", new Need("compat.client.LegacyGearPlatform", true, "preview"));
        NEEDS.put("IconMixin", new Need("compat.client.SummonerRelicIconProperty1211", true, "selectedRelicIcon"));
        NEEDS.put("ScreenMixin", new Need("compat.client.SummonerScreen1211", true, "renderSkills", "renderSkillTooltip"));
    }
    private static final Set<String> GOOD = new HashSet<>(); private static Boolean ready; private static String why = "";

    /** Whether the mod is there in a version these mixins know. */
    private static String version() { var l = LoadingModList.get(); var f = l == null ? null : l.getModFileById(MOD); return f == null ? null : f.versionString(); }
    private static boolean known(String v) { return v != null && v.startsWith("0.6."); }

    /** Asked once, when items and creatures are registered. */
    public static synchronized boolean ready() {
        if (ready != null) return ready; String v = version(); if (v == null) return ready = false;
        if (!known(v)) why = "version " + v + " of Echo Warrior is not known to them (0.6.x is)";
        else for (var e : NEEDS.entrySet()) {
            Need n = e.getValue(); if (n.client && !FMLEnvironment.dist.isClient()) continue;
            try { Class.forName(P + n.target, false, Join.class.getClassLoader()); if (!GOOD.contains(e.getKey())) { why = "Echo Warrior " + v + " has changed in " + n.target; break; } } catch (Throwable x) { why = "Echo Warrior " + v + " has no " + n.target + " (" + x + ")"; break; }
        }
        if (why.isEmpty()) try { Heroes.check(); } catch (Throwable x) { why = "Echo Warrior " + v + " did not take them (" + x + ")"; }
        ready = why.isEmpty(); if (ready) LOG.info("{} Echoes of the sea have joined Echo Warrior {}", Cast.ALL.size(), v); else LOG.warn("The Echoes of the sea sleep: {}. Their relics and they themselves are kept as they are.", why); return ready;
    }
    /** Why they sleep although Echo Warrior is there, for operators; empty when all is well or the mod is missing. */
    public static String why() { return why; }

    // ---------------------------------------------------------------- the mixins

    @Override public void onLoad(String pack) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return known(version()); }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String t, ClassNode c, String m, IMixinInfo i) {}
    @Override public void postApply(String t, ClassNode c, String mixin, IMixinInfo info) {
        String name = mixin.substring(mixin.lastIndexOf('.') + 1); Need n = NEEDS.get(name); if (n == null) return;
        for (String m : n.methods) { boolean found = false; for (MethodNode q : c.methods) if (q.name.equals(m)) for (AbstractInsnNode a : q.instructions) if (a instanceof MethodInsnNode k && k.name.contains("endlessocean$")) found = true; if (!found) return; }
        GOOD.add(name);
    }
}
