package com.raftime.endlessocean.test;

import com.raftime.endlessocean.EOConfig;
import com.raftime.endlessocean.crew.*;
import com.raftime.endlessocean.echo.*;
import com.raftime.endlessocean.session.SeaData;
import com.raftime.endlessocean.skill.Skills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Our Echoes as warriors of Echo Warrior (-Dendlessocean.echotest=true): relic, call, follow, fight, modes, level, save, home. Without the mod
 * it checks the other half: relics and Echoes that sleep, keep every line of their data and hurt nobody.
 */
public final class EchoTest {
    private EchoTest() {}
    private static int checks, failed, wait = 100, waited; private static boolean built; private static final ArrayDeque<Object[]> STEPS = new ArrayDeque<>(); private static MinecraftServer srv; private static ServerLevel l; private static ServerPlayer p; private static Vec3 at; private static ItemStack box; private static Mob echo, foe; private static double n1; private static CompoundTag kept;
    private static final String ONLY = System.getProperty("endlessocean.echotest.who", "lucerne_hale");
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static void step(int after, String n, Runnable r) { STEPS.add(new Object[]{after, n, r, null}); }
    private static void when(int most, String n, java.util.function.BooleanSupplier b, Runnable r) { STEPS.add(new Object[]{most, n, r, b}); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (!built) { built = true; srv = e.getServer(); l = srv.overworld(); try { script(); } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); } }
        for (ServerPlayer q : srv.getPlayerList().getPlayers()) if (q.connection != null) q.connection.resetPosition();
        if (STEPS.isEmpty()) { if (wait == -99) return; wait = -99; System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); srv.halt(false); return; }
        Object[] s = STEPS.peek(); waited++; if (s[3] == null ? waited <= (int) s[0] : waited < (int) s[0] && !((java.util.function.BooleanSupplier) s[3]).getAsBoolean()) return;
        STEPS.poll(); waited = 0; try { ((Runnable) s[2]).run(); } catch (Throwable t) { check((String) s[1], false, "threw " + t); t.printStackTrace(); }
    }

    private static void script() {
        step(0, "world", () -> {
            SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); l.setDayTime(18000); System.out.println("[XTEST] note Echo Warrior present " + Echoes.present() + ", joined " + Join.ready() + " " + Join.why());
            check("there are sixty people, and a relic for each", Cast.ALL.size() == 60 && EchoReg.RELICS.values().stream().allMatch(r -> BuiltInRegistries.ITEM.getKey(r.get()).getPath().endsWith("_relic")), Cast.ALL.size() + ""); check("they join exactly where the mod is", Join.ready() == Echoes.present(), Join.why());
            p = ShipTest.mock(srv, "Finder"); p.setGameMode(GameType.SURVIVAL); at = new Vec3(8.5, 150, 8.5); for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) l.setBlock(BlockPos.containing(at).offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16); p.teleportTo(l, at.x, at.y, at.z, 0, 0); l.getChunkSource().move(p);
        });
        if (Join.ready()) joined(); else asleep();
    }

    // ---------------------------------------------------------------- without the mod

    private static void asleep() {
        step(20, "sleeping relic", () -> {
            ItemStack s = new ItemStack(EchoReg.RELICS.get("lucerne_hale").get()); CompoundTag t = new CompoundTag(); t.putString("EchoRelicId", UUID.randomUUID().toString()); t.putInt("Level", 17); s.set(DataComponents.CUSTOM_DATA, CustomData.of(t)); BlockPos b = BlockPos.containing(at).east(2); l.setBlock(b, Blocks.CHEST.defaultBlockState(), 3); ((ChestBlockEntity) l.getBlockEntity(b)).setItem(5, s);
            CompoundTag n = l.getBlockEntity(b).saveWithFullMetadata(l.registryAccess()); ChestBlockEntity again = (ChestBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(b, l.getBlockState(b), n, l.registryAccess()); check("a relic keeps everything while it sleeps", ItemStack.isSameItemSameComponents(s, again.getItem(5)), again.getItem(5).getComponentsPatch() + "");
        });
        step(5, "sleeping Echo", () -> {
            kept = new CompoundTag(); kept.putString("id", "endlessocean:pirate_echo"); kept.putUUID("UUID", UUID.randomUUID()); kept.put("Pos", doubles(at.x + 3, at.y, at.z)); kept.putString("Who", "lucerne_hale"); kept.putString("SummonerUuid", UUID.randomUUID().toString()); kept.putLong("BindingGeneration", 9); kept.putFloat("Health", 11.5f); CompoundTag k = new CompoundTag(); k.putInt("cool", 77); kept.put("SeaSkills", k);
            Entity e = EntityType.loadEntityRecursive(kept.copy(), l, x -> x); check("a sleeping Echo loads", e instanceof SleepingEcho && l.addFreshEntity(e), e + "");
        });
        step(60, "still asleep", () -> {
            Entity e = l.getEntity(kept.getUUID("UUID")); check("it stays where it was and bothers nobody", e != null && e.position().distanceTo(new Vec3(at.x + 3, at.y, at.z)) < .01 && !e.hurt(l.damageSources().generic(), 50), e + ""); if (e == null) return; CompoundTag o = new CompoundTag(); e.save(o); boolean same = true; for (String k : kept.getAllKeys()) same &= kept.get(k).equals(o.get(k)); check("and saves every line it came with", same, o + "");
        });
    }
    private static net.minecraft.nbt.ListTag doubles(double... d) { var t = new net.minecraft.nbt.ListTag(); for (double x : d) t.add(net.minecraft.nbt.DoubleTag.valueOf(x)); return t; }

    // ---------------------------------------------------------------- with the mod

    private static Object ask(String cls, String m, Object... a) { try { for (var q : Class.forName("com.yuriscat.echowarrior.compat." + cls).getMethods()) if (q.getName().equals(m) && q.getParameterCount() == a.length) { boolean fits = true; for (int i = 0; i < a.length; i++) fits &= q.getParameterTypes()[i].isPrimitive() || q.getParameterTypes()[i].isInstance(a[i]); if (fits) return q.invoke(null, a); } throw new NoSuchMethodException(cls + "." + m); } catch (ReflectiveOperationException x) { throw new IllegalStateException(x.getCause() == null ? x : x.getCause()); } }
    /** A full summoner with somebody's relic in it. */
    static ItemStack box(String who) { ItemStack b = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", "test_echo_summoner"))); ask("item.EchoSummonerItem1211", "setRelicStack", b, new ItemStack(EchoReg.RELICS.get(who).get())); ask("item.SummonerFuel1211", "setAmount", b, ask("item.SummonerFuel1211", "capacity")); return b; }
    static void dismiss(ServerLevel w, ItemStack b) { ask("binding.EchoBindingSystem1211", "dismiss", w, b); }
    private static ItemStack relic() { return (ItemStack) ask("binding.EchoBindingSystem1211", "relic", l, Echoes.id(box)); }
    private static Mob find() { for (Entity e : l.getAllEntities()) if (e instanceof Performer && e instanceof Mob m && m.isAlive() && p.getUUID().equals(Echoes.owner(m))) return m; return null; }
    private static Mob foe(EntityType<? extends Mob> t, double x, double z) { Mob m = t.create(l); m.moveTo(at.x + x, at.y, at.z + z, 0, 0); m.setPersistenceRequired(); m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); m.setHealth(200); l.addFreshEntity(m); return m; }

    private static void joined() {
        for (String who : ONLY.equals("all") ? EchoReg.RELICS.keySet() : List.of(ONLY.split(","))) one(who);
    }
    private static void one(String who) {
        Cast.Hero h = Cast.of(who); String n = h.name();
        step(5, who, () -> {
            ItemStack r = new ItemStack(EchoReg.RELICS.get(who).get()); check(n + ": a player gets the relic", !r.isEmpty(), r.getHoverName().getString());
            box = box(who); p.getInventory().clearContent(); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box); String said = Echoes.plain(p, box); echo = find();
            check(n + " answers the summoner", echo instanceof Performer q && q.who().equals(who), said + " " + echo); if (echo == null) return; check(n + " has the numbers of the design at level 1", Math.abs(echo.getMaxHealth() - h.health()) < h.health() * .25 + .1 && echo.getName().getString().equals(n), echo.getMaxHealth() + " health of " + h.health() + ", attack " + echo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) + " of " + h.attack() + ", armor " + echo.getArmorValue() + ", " + echo.getName().getString());
        });
        step(20, "follow", () -> p.teleportTo(l, at.x + 16, at.y, at.z + 10, 0, 0)); when(300, "followed", () -> echo != null && echo.distanceTo(p) < 7, () -> check(n + " follows", echo != null && echo.distanceTo(p) < 7, echo == null ? "gone" : echo.distanceTo(p) + " blocks"));
        step(5, "enemy", () -> { p.teleportTo(l, at.x, at.y, at.z, 0, 0); foe = foe(EntityType.HUSK, 9, 0); p.attack(foe); n1 = foe.getHealth(); });
        when(500, "fight", () -> n1 - foe.getHealth() > h.attack() * 3, () -> { check(n + " fights whom its owner fights", foe.getHealth() < n1 - 1, n1 + " to " + foe.getHealth() + " health in " + waitedText()); check("the skill engine moves " + n, echo instanceof Performer q && !q.move().isEmpty(), echo instanceof Performer q ? q.move() : "-"); });
        when(700, "skill", () -> echo instanceof com.raftime.endlessocean.skill.Caster c && Skills.cooldown(c, 0) < 1, () -> check(n + " uses the active skill", echo instanceof com.raftime.endlessocean.skill.Caster c && Skills.cooldown(c, 0) < 1, "gauge " + ask("item.EchoRelicState1211", "activeSkillChargeProgress", relic(), l.getGameTime())));
        step(10, "peace", () -> { foe.discard(); check(n + " hurts neither its owner nor the ground", p.getHealth() == p.getMaxHealth() && l.getBlockState(BlockPos.containing(at).below()).is(Blocks.SMOOTH_STONE), ""); });
        step(20, "learn", () -> { ItemStack r = relic(); int was = (int) ask("item.EchoRelicProgress1211", "level", r); ask("item.EchoRelicProgress1211", "addExperience", r, 5000); ask("binding.EchoBindingSystem1211", "persistRelic", l, Echoes.id(box), r); check(n + " learns", (int) ask("item.EchoRelicProgress1211", "level", relic()) > was, was + " to " + ask("item.EchoRelicProgress1211", "level", relic())); n1 = echo.getMaxHealth(); });
        step(45, "grown", () -> { check(n + " grows with the relic", echo.getMaxHealth() > n1, n1 + " to " + echo.getMaxHealth()); CompoundTag t = new CompoundTag(); echo.saveWithoutId(t); check(n + " is saved with name, owner and skills", t.getString("Who").equals(who) && t.hasUUID("EchoOwner") && t.contains("SeaSkills"), t.getAllKeys() + ""); echo.setHealth(5); });
        step(5, "home", () -> { ask("binding.EchoBindingSystem1211", "dismiss", l, box); }); step(10, "gone home", () -> { check(n + " goes home", find() == null, find() + ""); String said = Echoes.plain(p, box); echo = find(); check(n + " comes again", echo instanceof Performer q && q.who().equals(who), said); });
        step(10, "end", () -> { ask("binding.EchoBindingSystem1211", "dismiss", l, box); });
    }
    private static String waitedText() { return "the time given"; }
}
