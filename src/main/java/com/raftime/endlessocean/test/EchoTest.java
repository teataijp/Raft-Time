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
            srv.tickRateManager().setTickRate(80); SeaData.get(srv).nextStorm = Long.MAX_VALUE / 2; EOConfig.WIND_SHIFT.set(0.0); srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, srv); l.setDayTime(18000); System.out.println("[XTEST] note Echo Warrior present " + Echoes.present() + ", joined " + Join.ready() + " " + Join.why());
            check("there are sixty people, and a relic for each", Cast.ALL.size() == 60 && EchoReg.RELICS.values().stream().allMatch(r -> BuiltInRegistries.ITEM.getKey(r.get()).getPath().endsWith("_relic")), Cast.ALL.size() + ""); check("they join exactly where the mod is", Join.ready() == Echoes.present(), Join.why());
            p = ShipTest.mock(srv, "Finder"); p.setGameMode(GameType.SURVIVAL); at = new Vec3(8.5, 150, 8.5); for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) l.setBlock(BlockPos.containing(at).offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16); p.teleportTo(l, at.x, at.y, at.z, 0, 0); l.getChunkSource().move(p);
        });
        if (TRIP) { trip(); return; } if (Join.ready()) joined(); else asleep();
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
        finds(); archer(); for (String who : ONLY.equals("all") ? EchoReg.RELICS.keySet() : List.of(ONLY.split(","))) one(who);
    }
    // ---------------------------------------------------------------- one world: with the mod, without it, with it again

    private static final boolean TRIP = Boolean.getBoolean("endlessocean.echotest.trip");
    private static java.nio.file.Path memo() { return srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("echo_trip.nbt"); }
    private static void trip() {
        BlockPos c = new BlockPos(11, 150, 8);
        step(60, "trip", () -> { try {
            if (!java.nio.file.Files.exists(memo())) {
                check("trip 1: the mod is here", Join.ready(), Join.why()); box = box("lucerne_hale"); p.getInventory().clearContent(); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box); Echoes.plain(p, box); echo = find(); check("trip 1: she has come", echo != null, echo + "");
                l.setBlock(c, Blocks.CHEST.defaultBlockState(), 3); ItemStack r = new ItemStack(EchoReg.RELICS.get("brin_tallow").get()); ask("item.EchoRelicState1211", "ensureInitialized", r, l.random); ask("item.EchoRelicProgress1211", "addExperience", r, 3000); ((ChestBlockEntity) l.getBlockEntity(c)).setItem(4, r);
                CompoundTag t = new CompoundTag(); t.put("relic", r.save(l.registryAccess())); t.putUUID("echo", echo.getUUID()); t.putUUID("box", Echoes.id(box)); t.putInt("start", 1); net.minecraft.nbt.NbtIo.write(t, memo()); return;
            }
            CompoundTag t = net.minecraft.nbt.NbtIo.read(memo()); int n = t.getInt("start") + 1; t.putInt("start", n); net.minecraft.nbt.NbtIo.write(t, memo()); check("trip " + n + ": the mod is " + (n == 2 ? "gone" : "back"), Join.ready() == (n != 2), Join.why());
            ItemStack r = l.getBlockEntity(c) instanceof ChestBlockEntity b ? b.getItem(4) : ItemStack.EMPTY; check("trip " + n + ": the relic lies in its chest with all it has learnt", !r.isEmpty() && r.save(l.registryAccess()).equals(t.getCompound("relic")), r.isEmpty() ? "empty" : r.save(l.registryAccess()) + " was " + t.getCompound("relic"));
            Entity e = l.getEntity(t.getUUID("echo")); check("trip " + n + ": she is still where she stood, " + (n == 2 ? "asleep" : "awake"), n == 2 ? e instanceof SleepingEcho : e instanceof Performer q && q.who().equals("lucerne_hale"), e + ""); if (n == 2 || e == null) return;
            check("trip 3: she still belongs to her summoner and her owner", p.getUUID().equals(Echoes.owner(e)) && e.isAlive() && ask("binding.EchoBindingSystem1211", "isActive", l, t.getUUID("box")) == Boolean.TRUE, Echoes.owner(e) + ""); echo = (Mob) e;
        } catch (java.io.IOException x) { throw new java.io.UncheckedIOException(x); } });
        step(200, "on", () -> { if (echo != null) check("and lives on", echo.isAlive() && !echo.isRemoved(), echo + ""); });
    }

    // ---------------------------------------------------------------- finds

    private static void finds() {
        step(5, "finds", () -> {
            var table = srv.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("endlessocean", "chests/main"))); var ps = new net.minecraft.world.level.storage.loot.LootParams.Builder(l).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, at).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, p).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            p.getInventory().clearContent(); List<String> found = new ArrayList<>(); int n = 0; for (; n < 6000 && found.size() < 61; n++) for (ItemStack i : table.getRandomItems(ps)) { String k = BuiltInRegistries.ITEM.getKey(i.getItem()).toString(); if (k.startsWith("endlessocean:") && k.endsWith("_relic")) found.add(k); }
            check("chests hold relics at a small chance", found.size() == 61 && n > 450 && n < 1700, found.size() + " in " + n + " chests"); int trials = 0, odd = 0; for (var k : srv.reloadableRegistries().getKeys(net.minecraft.core.registries.Registries.LOOT_TABLE)) if (k.getNamespace().equals("endlessocean") && k.getPath().startsWith("chests/temple/")) { trials++; var x = srv.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, k)); for (int i = 0; i < 150; i++) for (ItemStack q : x.getRandomItems(ps)) if (BuiltInRegistries.ITEM.getKey(q.getItem()).getPath().endsWith("_relic")) odd++; }
            check("trials pay no relics", trials >= 7 && odd == 0, odd + " in " + trials + " tables"); check("nobody comes twice before all sixty have been found", new HashSet<>(found.subList(0, Math.min(60, found.size()))).size() == 60, "");
        });
    }

    private static ServerPlayer far; private static int chunks; private static long began; private static double usual;
    /** The mod's own archer, with somebody very far away: she must not load the world between them. */
    private static void archer() {
        step(5, "archer", () -> { box = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", "test_echo_summoner"))); ask("item.EchoSummonerItem1211", "setRelicStack", box, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("echo_warrior", "egyptian_archer_relic")))); ask("item.SummonerFuel1211", "setAmount", box, ask("item.SummonerFuel1211", "capacity")); p.getInventory().clearContent(); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box); String said = Echoes.plain(p, box); echo = null; for (Entity e : l.getAllEntities()) if (e instanceof Mob m && Echoes.real(m) && m.isAlive()) echo = m; check("the mod's archer comes", echo != null, said); far = ShipTest.mock(srv, "Faraway"); far.setGameMode(GameType.SURVIVAL); far.teleportTo(l, at.x, at.y, at.z + 3, 0, 0); });
        for (double off : new double[]{3000, 20479000}) {
            step(30, "usual", () -> began = System.nanoTime()); step(30, "away", () -> { usual = (System.nanoTime() - began) / 30e6; if (far == null) return; far.setPosRaw(at.x + off, at.y + 100, at.z); chunks = l.getChunkSource().getLoadedChunksCount(); began = System.nanoTime(); });
            step(30, "watched", () -> { int more = l.getChunkSource().getLoadedChunksCount() - chunks; double ms = (System.nanoTime() - began) / 30e6; check("an archer does not load the world up to a player " + (int) off + " blocks away", more < 60 && ms < 100 + 2 * usual, more + " chunks more, " + Math.round(ms) + " ms a tick, " + Math.round(usual) + " without anybody far away"); if (far != null) far.setPosRaw(at.x, at.y, at.z + 3); });
        }
        step(5, "archer home", () -> { dismiss(l, box); if (far != null) srv.getPlayerList().remove(far); far = null; });
    }

    private static void one(String who) {
        Cast.Hero h = Cast.of(who); String n = h.name();
        step(5, who, () -> {
            ItemStack r = new ItemStack(EchoReg.RELICS.get(who).get()); check(n + ": a player gets the relic", !r.isEmpty(), r.getHoverName().getString());
            box = box(who); p.getInventory().clearContent(); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box); String said = Echoes.plain(p, box); echo = find();
            check(n + " answers the summoner", echo instanceof Performer q && q.who().equals(who), said + " " + echo); if (echo == null) return; check(n + " has the numbers of the design at level 1", Math.abs(echo.getMaxHealth() - h.health()) < h.health() * .25 + .1 && echo.getName().getString().equals(n), echo.getMaxHealth() + " health of " + h.health() + ", attack " + echo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) + " of " + h.attack() + ", armor " + echo.getArmorValue() + ", " + echo.getName().getString());
        });
        step(20, "follow", () -> { if (echo != null) Skills.reach((com.raftime.endlessocean.skill.Caster) echo); p.teleportTo(l, at.x + 16, at.y, at.z + 10, 0, 0); }); when(300, "followed", () -> echo != null && echo.distanceTo(p) < 7, () -> check(n + " follows", echo != null && echo.distanceTo(p) < 7, echo == null ? "gone" : echo.distanceTo(p) + " blocks"));
        step(5, "enemy", () -> { p.teleportTo(l, at.x, at.y, at.z, 0, 0); foe = foe(EntityType.HUSK, 9, 0); for (int i = 0; i < 20 && foe.isRemoved(); i++) { l.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, foe.getBoundingBox().inflate(4)).forEach(Entity::discard); foe = foe(EntityType.HUSK, 9, 0); } /* a mod of the pack puts a shiny one in the place of one in some hundred */ p.attack(foe); n1 = foe.getHealth(); });
        when(500, "fight", () -> n1 - foe.getHealth() > h.attack() * 3, () -> { check(n + " fights whom its owner fights", foe.getHealth() < n1 - 1, n1 + " to " + foe.getHealth() + " health in " + waitedText() + (foe.getHealth() < n1 - 1 ? "" : state())); check("the skill engine moves " + n, echo instanceof Performer q && !q.move().isEmpty(), echo instanceof Performer q ? q.move() : "-"); });
        step(1, "a scratch", () -> { if (echo != null && Skills.cooldown((com.raftime.endlessocean.skill.Caster) echo, 0) >= 1) { echo.setHealth(echo.getMaxHealth()); echo.hurt(l.damageSources().magic(), echo.getMaxHealth() * 0.5f); foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(0.5); } }); // some skills mend, and wait for something to mend
        when(700, "skill", () -> echo instanceof com.raftime.endlessocean.skill.Caster c && Skills.cooldown(c, 0) < 1, () -> check(n + " uses the active skill", echo instanceof com.raftime.endlessocean.skill.Caster c && Skills.cooldown(c, 0) < 1, "gauge " + ask("item.EchoRelicState1211", "activeSkillChargeProgress", relic(), l.getGameTime())));
        step(10, "peace", () -> { foe.discard(); check(n + " hurts neither its owner nor the ground", p.getHealth() == p.getMaxHealth() && l.getBlockState(BlockPos.containing(at).below()).is(Blocks.SMOOTH_STONE), ""); });
        step(20, "learn", () -> { ItemStack r = relic(); int was = (int) ask("item.EchoRelicProgress1211", "level", r); ask("item.EchoRelicProgress1211", "addExperience", r, 5000); ask("binding.EchoBindingSystem1211", "persistRelic", l, Echoes.id(box), r); check(n + " learns", (int) ask("item.EchoRelicProgress1211", "level", relic()) > was, was + " to " + ask("item.EchoRelicProgress1211", "level", relic())); n1 = echo.getMaxHealth(); });
        step(45, "grown", () -> { check(n + " grows with the relic", echo.getMaxHealth() > n1, n1 + " to " + echo.getMaxHealth() + ", level " + ask("item.EchoRelicProgress1211", "level", relic()) + ", alive " + echo.isAlive() + " " + echo.isRemoved() + ", ticks " + echo.tickCount + ", state " + ask("binding.EchoBindingSystem1211", "isActive", l, Echoes.id(box))); CompoundTag t = new CompoundTag(); echo.saveWithoutId(t); check(n + " is saved with name, owner and skills", t.getString("Who").equals(who) && t.hasUUID("EchoOwner") && t.contains("SeaSkills"), t.getAllKeys() + ""); echo.setHealth(5); });
        step(5, "home", () -> { ask("binding.EchoBindingSystem1211", "dismiss", l, box); }); step(10, "gone home", () -> { check(n + " goes home", find() == null, find() + ""); String said = Echoes.plain(p, box); echo = find(); check(n + " comes again", echo instanceof Performer q && q.who().equals(who), said); });
        step(10, "end", () -> { ask("binding.EchoBindingSystem1211", "dismiss", l, box); });
    }
    /** Everything that could keep them from fighting. */
    private static String state() {
        if (echo == null) return "; nobody there"; var c = (com.raftime.endlessocean.skill.Caster) echo; StringBuilder s = new StringBuilder("; at " + echo.position() + " health " + echo.getHealth() + " removed " + echo.getRemovalReason() + ", target " + echo.getTarget() + ", busy " + Skills.busy(c) + " held " + Skills.held(c) + " reach " + Skills.reach(c) + ", effects " + echo.getActiveEffects() + "; foe " + foe + " removed " + foe.getRemovalReason() + " after " + foe.tickCount + ", may be fought " + echo.canAttack(foe) + ", seen " + echo.getSensing().hasLineOfSight(foe) + ", invulnerable " + foe.isInvulnerable() + ", effects " + foe.getActiveEffects() + "; owner at " + p.position() + " last hit " + p.getLastHurtMob() + " " + (p.tickCount - p.getLastHurtMobTimestamp()) + " ago; near:");
        for (Entity e : l.getEntities((Entity) null, new net.minecraft.world.phys.AABB(at, at).inflate(26))) s.append(' ').append(e); ItemStack r = relic(); return s + "; relic " + r.getComponentsPatch();
    }
    private static String waitedText() { return "the time given"; }
}
