package com.raftime.endlessocean.hook;

import org.objectweb.asm.tree.*;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.*;

import java.util.*;

/**
 * Some of our mixins are not required: when another mod has rewritten the place they look for, the game starts all the same and only that one thing is missing. This tells
 * whether they took hold, with one warning in the log at the start. It keeps the finished class the mixins were put into and looks whether anything in it calls them.
 * Loaded before the game: nothing of Minecraft may be named here.
 */
public final class Hooks implements IMixinConfigPlugin {
    private static final Map<String, String> OPTIONAL = new LinkedHashMap<>();
    static {
        OPTIONAL.put("eo$aboard", "players do not come back on their ship but at their bed"); OPTIONAL.put("eo$die", "graves and dropped things do not come to the deck");
        OPTIONAL.put("eo$told", "after a death the player may for a moment be taken to be elsewhere"); OPTIONAL.put("eo$drop", "things dropped without a grave mod do not come to the deck");
    }
    private static volatile ClassNode player;

    /** What did not take hold, in words, or null when the class has not been seen. */
    public static List<String> missing() {
        ClassNode c = player; if (c == null) return null; Set<String> called = new HashSet<>();
        for (MethodNode m : c.methods) for (AbstractInsnNode i : m.instructions) if (i instanceof MethodInsnNode n && n.owner.equals(c.name)) for (String k : OPTIONAL.keySet()) if (n.name.endsWith(k) && !m.name.equals(n.name)) called.add(k);
        List<String> out = new ArrayList<>(); OPTIONAL.forEach((k, v) -> { if (!called.contains(k)) out.add(v); }); return out;
    }
    /** Once, when the server is up. */
    public static void report() {
        var log = LoggerFactory.getLogger("Endless Ocean"); List<String> m; try { m = missing(); } catch (RuntimeException | LinkageError x) { log.warn("Could not look whether all changes to the game took hold", x); return; }
        if (m == null) log.warn("Could not look whether the respawn on ships and the graves on deck took hold"); else if (!m.isEmpty()) log.warn("Another mod has changed what happens when a player dies, so some of ours is off: {}", String.join("; ", m)); else log.info("Respawn on ships and graves on deck are in place");
    }

    @Override public void postApply(String target, ClassNode c, String mixin, IMixinInfo info) { if (target.replace('/', '.').equals("net.minecraft.server.level.ServerPlayer")) player = c; }
    @Override public void onLoad(String pack) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> ours, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode c, String mixin, IMixinInfo info) {}
}
