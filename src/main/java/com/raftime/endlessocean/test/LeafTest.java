package com.raftime.endlessocean.test;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.isles.IslePlacer;
import com.raftime.endlessocean.isles.build.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.io.*;
import java.util.*;

/** Our autumn leaves are leaves like any other, and islands drawn before there were any keep the ones they had (-Dendlessocean.leaftest=true). */
public final class LeafTest {
    private LeafTest() {}
    private static int ticks, checks, failed; private static ServerLevel l; private static BlockPos o; private static Block[] OURS;
    private static void check(String n, boolean ok, String d) { checks++; if (!ok) failed++; System.out.println("[XTEST] " + (ok ? "ok   " : "FAIL ") + n + ": " + d); }
    private static Map<Item, Integer> drops(Block b, ItemStack tool, int n) {
        Map<Item, Integer> m = new HashMap<>(); for (int i = 0; i < n; i++) for (ItemStack s : Block.getDrops(b.defaultBlockState(), l, o, null, null, tool)) m.merge(s.getItem(), s.getCount(), Integer::sum); return m;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        try {
            if (ticks++ == 0) { OURS = new Block[]{Reg.AUTUMN_LEAVES.get(), Reg.GOLDEN_LEAVES.get()}; l = e.getServer().overworld(); o = new BlockPos(l.getSharedSpawnPos().getX(), 200, l.getSharedSpawnPos().getZ()); blocks(); grass(); old();
                // two crowns: one at a trunk, one without; one more that the islands set
                for (int i = 0; i < 2; i++) { BlockState s = OURS[i].defaultBlockState(); BlockPos q = o.offset(0, 0, i * 12); l.setBlock(q, Blocks.OAK_LOG.defaultBlockState(), 3); for (int x = 1; x < 4; x++) l.setBlock(q.offset(x, 0, 0), s, 3); l.setBlock(q.offset(0, 5, 0), s, 3); l.setBlock(q.offset(0, 8, 0), s.setValue(LeavesBlock.PERSISTENT, true), 3); } }
            if (ticks == 40) for (int i = 0; i < 2; i++) for (int y : new int[]{0, 5, 8}) for (int x = 1; x < 4; x++) { BlockPos q = o.offset(y == 0 ? x : 0, y, i * 12); BlockState s = l.getBlockState(q); if (s.isRandomlyTicking()) s.randomTick(l, q, l.random); }
            if (ticks == 60) {
                for (int i = 0; i < 2; i++) { BlockPos q = o.offset(0, 0, i * 12); String n = OURS[i].getName().getString(); boolean stay = true; for (int x = 1; x < 4; x++) stay &= l.getBlockState(q.offset(x, 0, 0)).is(OURS[i]) && l.getBlockState(q.offset(x, 0, 0)).getValue(LeavesBlock.DISTANCE) == x;
                    check(n + " by a trunk stay", stay, l.getBlockState(q.offset(3, 0, 0)) + ""); check(n + " without one decay", l.getBlockState(q.offset(0, 5, 0)).isAir(), l.getBlockState(q.offset(0, 5, 0)) + ""); check(n + " of an island stay without one", l.getBlockState(q.offset(0, 8, 0)).is(OURS[i]), ""); }
                System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); e.getServer().halt(false);
            }
        } catch (Throwable t) { t.printStackTrace(); check("script", false, t + ""); System.out.println("[XTEST] DONE " + checks + " checks, " + failed + " failed"); ticks = 1000; e.getServer().halt(false); }
    }
    private static void blocks() {
        ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE); silk.enchant(l.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        for (Block b : OURS) {
            BlockState s = b.defaultBlockState(), oak = Blocks.OAK_LEAVES.defaultBlockState(); String n = b.getName().getString(); Item own = b.asItem(), sapling = b == OURS[0] ? Items.OAK_SAPLING : Items.BIRCH_SAPLING;
            check(n + " are leaves to everybody", b instanceof LeavesBlock && s.is(BlockTags.LEAVES) && new ItemStack(b).is(ItemTags.LEAVES) && s.is(BlockTags.MINEABLE_WITH_HOE), "");
            check(n + " are as hard and sound as oak leaves", s.getDestroySpeed(l, o) == oak.getDestroySpeed(l, o) && s.getSoundType() == oak.getSoundType() && s.getPistonPushReaction() == oak.getPistonPushReaction() && !s.isSuffocating(l, o) && !s.isRedstoneConductor(l, o) && s.isValidSpawn(l, o, net.minecraft.world.entity.EntityType.PARROT) && !s.isValidSpawn(l, o, net.minecraft.world.entity.EntityType.ZOMBIE) && s.getLightBlock(l, o) == oak.getLightBlock(l, o), "light " + s.getLightBlock(l, o));
            check(n + " burn like them", s.getFlammability(l, o, Direction.UP) == oak.getFlammability(l, o, Direction.UP) && s.getFireSpreadSpeed(l, o, Direction.UP) == oak.getFireSpreadSpeed(l, o, Direction.UP) && s.isFlammable(l, o, Direction.UP), s.getFlammability(l, o, Direction.UP) + " " + s.getFireSpreadSpeed(l, o, Direction.UP));
            check(n + " show in their colour on a map", s.getMapColor(l, o) == (b == OURS[0] ? MapColor.COLOR_ORANGE : MapColor.COLOR_YELLOW), ""); check(n + " hold water", s.setValue(LeavesBlock.WATERLOGGED, true).getFluidState().is(Fluids.WATER), "");
            var c = own.builtInRegistryHolder().getData(NeoForgeDataMaps.COMPOSTABLES); check(n + " can be composted", c != null && Math.abs(c.chance() - .3f) < 1e-4, c + "");
            Map<Item, Integer> bare = drops(b, ItemStack.EMPTY, 4000), shears = drops(b, new ItemStack(Items.SHEARS), 50), soft = drops(b, silk, 50);
            check(n + " come whole with shears and silk touch, and alone", shears.equals(Map.of(own, 50)) && soft.equals(Map.of(own, 50)), shears + " " + soft);
            check(n + " drop a sapling now and then, and sticks", bare.keySet().equals(Set.of(sapling, Items.STICK)) && bare.get(sapling) > 130 && bare.get(sapling) < 280 && bare.get(Items.STICK) > 60 && bare.get(Items.STICK) < 200, bare + " of 4000 (a pack may add drops of its own)");
        }
    }
    private static void grass() {
        Block b = Reg.DRY_GRASS.get(); BlockState s = b.defaultBlockState(), g = Blocks.SHORT_GRASS.defaultBlockState(); Item own = b.asItem(); BlockPos p = o.offset(20, 0, 0);
        check("Dry grass gives way like short grass", s.canBeReplaced() && s.getDestroySpeed(l, p) == g.getDestroySpeed(l, p) && s.getCollisionShape(l, p).isEmpty() && s.getSoundType() == g.getSoundType() && s.getPistonPushReaction() == g.getPistonPushReaction() && s.is(BlockTags.REPLACEABLE) && s.is(BlockTags.SWORD_EFFICIENT), "");
        check("and burns like it", s.getFlammability(l, p, Direction.UP) == g.getFlammability(l, p, Direction.UP) && s.getFireSpreadSpeed(l, p, Direction.UP) == g.getFireSpreadSpeed(l, p, Direction.UP), s.getFlammability(l, p, Direction.UP) + " " + g.getFlammability(l, p, Direction.UP));
        List<String> on = new ArrayList<>(), off = new ArrayList<>(); for (Block q : new Block[]{Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.SAND, Blocks.RED_SAND, Blocks.TERRACOTTA, Blocks.STONE, Blocks.GRAVEL}) { l.setBlock(p.below(), q.defaultBlockState(), 3); (s.canSurvive(l, p) ? on : off).add(q.getDescriptionId().substring(16)); }
        check("it stands on grass, dirt and sand, not on stone", on.containsAll(List.of("grass_block", "dirt", "sand", "red_sand")) && off.contains("stone"), "on " + on + ", not on " + off); l.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 3);
        Map<Item, Integer> bare = drops(b, ItemStack.EMPTY, 4000), cut = drops(b, new ItemStack(Items.SHEARS), 50); check("shears take it whole, otherwise wheat seeds now and then", cut.equals(Map.of(own, 50)) && bare.keySet().equals(Set.of(Items.WHEAT_SEEDS)) && bare.get(Items.WHEAT_SEEDS) > 400 && bare.get(Items.WHEAT_SEEDS) < 600, cut + " " + bare + " of 4000");
        var c = own.builtInRegistryHolder().getData(NeoForgeDataMaps.COMPOSTABLES); check("it can be composted", c != null, c + "");
    }
    /** An island as 2.1.0-beta.1 wrote it: the same file with the older number in front. */
    private static void old() throws IOException {
        Volume v = new Volume(48, 48, 7, 24); v.ground(v.field((x, z, c) -> 6 - .3 * Math.sqrt(x * x + z * z))); v.flood(); v.tree(0, 0, "autumn", 1); v.tree(9, 0, "gold", 1); for (int i = 0; i < 6; i++) { int c = v.cell(-8 - i, 6); v.v[c * v.ny + v.floor(c) + 1] = Mat.WHEAT.id; } Baked now = Baked.of(v);
        ByteArrayOutputStream f = new ByteArrayOutputStream(); now.write(new DataOutputStream(f)); byte[] b = f.toByteArray(); Baked same = Baked.read(new DataInputStream(new ByteArrayInputStream(b))); check("drawings carry a new number", b[3] == 6, b[3] + ""); b[3] = 5; Baked was = Baked.read(new DataInputStream(new ByteArrayInputStream(b)));
        Map<String, Integer> a = count(same), c = count(was); check("a new island gets our leaves and grass", a.keySet().equals(Set.of("endlessocean:autumn_leaves", "endlessocean:golden_leaves", "endlessocean:dry_grass")), a + "");
        check("one begun before keeps the old ones, in the same places", c.keySet().equals(Set.of("minecraft:mangrove_leaves", "minecraft:birch_leaves", "minecraft:short_grass")) && c.get("minecraft:mangrove_leaves").equals(a.get("endlessocean:autumn_leaves")) && c.get("minecraft:birch_leaves").equals(a.get("endlessocean:golden_leaves")), c + "");
        ByteArrayOutputStream g = new ByteArrayOutputStream(); was.write(new DataOutputStream(g)); check("and still does when it is written again", count(Baked.read(new DataInputStream(new ByteArrayInputStream(g.toByteArray())))).equals(c), "");
    }
    private static Map<String, Integer> count(Baked b) {
        Map<String, Integer> m = new TreeMap<>(); for (int c = 0; c < b.nx * b.nz; c++) for (int y = 0; y < b.ny; y++) { BlockState s = IslePlacer.drawn(b, c, y); if (s != null && (s.getBlock() instanceof LeavesBlock && s.getValue(LeavesBlock.PERSISTENT) || s.getBlock() instanceof BushBlock)) m.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()) + "", 1, Integer::sum); } return m;
    }
}
