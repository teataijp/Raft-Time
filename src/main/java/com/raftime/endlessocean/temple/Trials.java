package com.raftime.endlessocean.temple;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.isles.*;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** The seven trials. */
final class Trials {
    private Trials() {}
    static Trial of(ServerLevel l, Site i, CompoundTag s, Runnable d) {
        return switch (i.key()) { case "heart_of_the_tide" -> new Heart(l, i, s, d); case "stormspire" -> new Spire(l, i, s, d); case "drowned_foundry" -> new Foundry(l, i, s, d); case "divers_well" -> new Well(l, i, s, d); case "causeway" -> new Causeway(l, i, s, d); case "reef_vault" -> new Vault(l, i, s, d); case "broadside_bastion" -> new Bastion(l, i, s, d); case "prism_chapel" -> new Prism(l, i, s, d); case "moth_archive" -> new Moth(l, i, s, d); case "sowers_stair" -> new Sow(l, i, s, d); case "bellows_of_the_sun" -> new Vanes(l, i, s, d); case "salt_weighhouse" -> new Weigh(l, i, s, d); default -> throw new IllegalArgumentException(i + " is no temple"); };
    }

    /** Three seals wake at low, middle and high water. When all burn, the petals over the Heart open. */
    static final class Heart extends Trial {
        private final List<BlockPos> seals = all("seal"); private final int[] at; private final Tide tide; private final int spout;
        Heart(ServerLevel l, Site i, CompoundTag s, Runnable d) {
            super(l, i, s, d); BlockPos c = at("tide"); int lo = c.getY(); at = new int[]{lo, lo + 4, lo + 9}; spout = at("fall.a").getY();
            tide = new Tide(c, r("tide"), r("gallery"), lo + 3, at[1], 30, new int[]{at[1], 460}, new int[]{at[2], 600}, new int[]{at[1], 460}, new int[]{at[0], 900}) { @Override void moved() { fall(); } }; lamps("seal", seals);
        }
        private void fall() { for (BlockPos q : span("fall")) for (int y = spout - 1; y > tide.level; y--) { BlockPos w = q.atY(y); if (l.isLoaded(w) && l.getBlockState(w).isAir()) l.setBlock(w, FALL, QUIET); } }
        @Override String name() { return "heart"; }
        @Override void restore() { for (int i = 0; i < seals.size(); i++) bulb(seals.get(i), lit(i)); fall(); }
        private void touch(int i) { light(i, seals.get(i)); if (lit() == 7) win(); }
        @Override void run(List<ServerPlayer> near, long t) {
            tide.run(t); if (won() || t % 5 != 0) return;
            for (int i = 0; i < 3; i++) if (!lit(i) && tide.level == at[i]) { if (t % 10 == 0) glow(seals.get(i), i == 0 ? ParticleTypes.GLOW : ParticleTypes.BUBBLE_POP, 4, .5); if (t % 40 == 0) for (ServerPlayer p : near) if (close(p, seals.get(i), 6)) tell(p, "awake"); }
        }
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
            int i = seals.indexOf(b); if (i < 0) return false; if (lit(i) || won()) return true; if (tide.level == at[i]) touch(i); else tell(p, i == 0 ? "wait_low" : i == 1 ? "wait_middle" : "wait_high"); return true;
        }
        @Override void open() { BlockPos c = at("bud"); double r = r("bud"); int n = (int) Math.ceil(r); for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) for (int y = 0; y < 7; y++) if (x * x + z * z < r * r) set(c.offset(x, y, z), AIR); }
        @Override public String state() { return "seals " + Integer.bitCount(lit()) + " of 3, water " + (tide.level - at[0]) + " of 9"; }
    }

    /** Bells on copper hoops, rung from the lowest up, while the storm picks out whoever stands under the sky. Metal draws it. */
    static final class Spire extends Trial {
        private final List<BlockPos> bells = all("hoop"); private BlockPos aim; private long strike, rest;
        Spire(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); for (int k = 0; k < bells.size(); k++) { BlockState now = l.getBlockState(bells.get(k)), look = now.is(Blocks.BELL) ? now : l.getBlockState(bells.get(k).above()).isAir() ? Blocks.BELL.defaultBlockState() : Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING); station("hoop" + k, bells.get(k), () -> look); } }
        @Override String name() { return "spire"; }
        @Override void restore() { for (BlockPos b : bells) if (l.isLoaded(b) && l.getBlockEntity(b) != null) l.sendBlockUpdated(b, l.getBlockState(b), l.getBlockState(b), 3); }
        private static int metal(LivingEntity e) { int n = 0; for (ItemStack a : e.getArmorSlots()) if (a.getItem() instanceof ArmorItem q && (q.getMaterial() == ArmorMaterials.IRON || q.getMaterial() == ArmorMaterials.GOLD || q.getMaterial() == ArmorMaterials.CHAIN || q.getMaterial() == ArmorMaterials.NETHERITE)) n++; return n; }
        @Override void run(List<ServerPlayer> near, long t) {
            if (won()) return; BlockPos base = at("spire"); int next = lit(); if (t % 10 == 0 && next < bells.size()) ring(next, 1);
            if (aim != null) {
                if (t % 2 == 0) for (int k = 0; k < 10; k++) { double a = k * .628 + t * .1, r = 2.6 * Math.min(1, (strike - t) / 30. + .15); l.sendParticles(ParticleTypes.ELECTRIC_SPARK, aim.getX() + .5 + r * Math.cos(a), aim.getY() + .15, aim.getZ() + .5 + r * Math.sin(a), 1, 0, .05, 0, 0); }
                if (t < strike) return; LightningBolt b = EntityType.LIGHTNING_BOLT.create(l); if (b != null) { b.moveTo(aim.getX() + .5, aim.getY(), aim.getZ() + .5); b.setVisualOnly(true); l.addFreshEntity(b); }
                for (ServerPlayer p : near) if (flat(p, aim) < 2.8 && Math.abs(p.getY() - aim.getY()) < 3.5) p.hurt(l.damageSources().lightningBolt(), 5 + 2.5f * metal(p)); aim = null; rest = t + 90 + l.random.nextInt(70); return;
            }
            if (rest == 0) rest = t + 120; if (t < rest || t % 10 != 0) return; ServerPlayer pick = null; double best = -1;
            for (ServerPlayer p : near) { BlockPos f = p.blockPosition(); if (p.isCreative() || flat(p, base) > r("spire") || p.getY() < base.getY() - 3 || !l.canSeeSky(f.above())) continue; double w = l.random.nextDouble() + metal(p); if (w > best) { best = w; pick = p; } }
            if (pick == null) return; aim = pick.blockPosition(); strike = t + 40; l.playSound(null, aim, Reg.SOUND_CHARGE.get(), SoundSource.WEATHER, 1.5f, 1.1f);
        }
        private void ring(int i, int n) { BlockPos b = bells.get(i); for (int k = 0; k < 8 * n; k++) { double a = l.random.nextDouble() * 6.283, r = 1.2 + n * .4; l.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.getX() + .5 + r * Math.cos(a), b.getY() + .5, b.getZ() + .5 + r * Math.sin(a), 1, 0, 0, 0, 0); } }
        /** Here `lit` counts the bells already rung. */
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
            int i = bells.indexOf(b); if (i < 0) return false; if (l.getBlockState(b).getBlock() instanceof BellBlock q) q.attemptToRing(l, b, null); if (won() || i < lit()) return true; if (i > lit()) { tell(p, "lower_first"); return true; }
            s.putInt("lit", i + 1); save(); ring(i, 4); l.playSound(null, b, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2, 1 + .15f * i); if (i + 1 == bells.size()) win(); else tell(p, "rung", i + 1, bells.size()); return true;
        }
        @Override void open() { for (BlockPos q : span("altar")) set(q, AIR); LightningBolt b = EntityType.LIGHTNING_BOLT.create(l); if (b != null) { b.moveTo(at("reward").getCenter()); b.setVisualOnly(true); l.addFreshEntity(b); } }
        @Override public String state() { return "bells " + lit() + " of " + bells.size(); }
    }

    /** The sluice lets lava into the crucible and the trip hammers wake. A lamp is set in every hammer's block: light it while the head is up. */
    static final class Foundry extends Trial {
        private static final int BEAT = 90, WARN = 55, FALLS = 70; private static final BlockState HEAD = Blocks.IRON_BLOCK.defaultBlockState(); private final List<BlockPos> hammers = all("hammer"); private final int[] up;
        Foundry(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); up = new int[hammers.size()]; Arrays.fill(up, -1); lamps("hammer", hammers); station("sluice", at("sluice"), () -> lamp(hot())); }
        @Override String name() { return "foundry"; }
        private boolean hot() { return s.getBoolean("hot"); }
        @Override void restore() { bulb(at("sluice"), hot()); for (int i = 0; i < hammers.size(); i++) bulb(hammers.get(i), lit(i)); }
        private int phase(int i, long t) { return (int) ((t + i * 30L) % BEAT); }
        private void head(int i, boolean raise) {
            if (up[i] == (raise ? 1 : 0)) return; BlockPos b = hammers.get(i); if (!l.isLoaded(b)) return; up[i] = raise ? 1 : 0;
            for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) for (int y = 1; y < 7; y++) set(b.offset(x, y, z), raise == y > 3 ? HEAD : x == 0 && z == 0 && !raise ? Blocks.DARK_OAK_LOG.defaultBlockState() : AIR);
        }
        @Override void run(List<ServerPlayer> near, long t) {
            if (!hot()) return; if (won()) { for (int i = 0; i < hammers.size(); i++) head(i, true); return; }
            for (int i = 0; i < hammers.size(); i++) {
                BlockPos b = hammers.get(i); int f = phase(i, t); if (f == 0 || up[i] < 0) { head(i, f < FALLS); if (f == 0) l.playSound(null, b, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1, .5f); }
                if (f >= WARN && f < FALLS && f % 5 == 0) { l.playSound(null, b, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1.6f, .7f); glow(b, ParticleTypes.SMOKE, 8, .9); }
                if (f == FALLS) {
                    for (ServerPlayer p : near) { double x = p.getX() - b.getX() - .5, z = p.getZ() - b.getZ() - .5, dy = p.getY() - b.getY(); if (Math.abs(x) > 2.4 || Math.abs(z) > 2.4 || dy < -1 || dy > 5) continue; p.hurt(l.damageSources().flyIntoWall(), 8); if (Math.abs(x) < 1.9 && Math.abs(z) < 1.9) { boolean side = Math.abs(x) > Math.abs(z); p.teleportTo(side ? b.getX() + .5 + Mth.sign(x) * 2.4 : p.getX(), b.getY(), side ? p.getZ() : b.getZ() + .5 + (z < 0 ? -2.4 : 2.4)); } }
                    head(i, false); l.playSound(null, b, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.3f, .55f); glow(b, ParticleTypes.LAVA, 6, 1);
                }
            }
        }
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
            if (b.equals(at("sluice"))) { if (!hot()) { s.putBoolean("hot", true); save(); bulb(b, true); pour(); for (ServerPlayer q : l.players()) if (flat(q, b) < 120) tell(q, "hot"); } return true; }
            int i = hammers.indexOf(b); if (i < 0) return false; if (won() || lit(i)) return true; if (!hot()) { tell(p, "cold"); return true; } if (up[i] != 1) return true;
            light(i, b); if (Integer.bitCount(lit()) == hammers.size()) win(); else tell(p, "struck", Integer.bitCount(lit()), hammers.size()); return true;
        }
        /** The gate falls and lava runs down the trough into the crucible, and out through the yard to the sea. */
        private void pour() {
            for (BlockPos q : span("gate")) set(q, AIR); BlockPos end = at("race.b"); for (BlockPos q : span("race")) if (!q.equals(end)) set(q, LAVA);
            BlockPos c = at("crucible"); double r = r("crucible"); for (int x = -4; x < 5; x++) for (int z = -4; z < 5; z++) if (x * x + z * z < r * r && l.getBlockState(c.offset(x, 0, z)).isAir()) set(c.offset(x, 0, z), LAVA); for (BlockPos q : span("runnel")) set(q, LAVA); l.playSound(null, c, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 3, .5f); l.playSound(null, end, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 3, .5f);
        }
        @Override public String state() { return (hot() ? "lava runs" : "sluice shut") + ", hammers " + Integer.bitCount(lit()) + " of " + hammers.size(); }
    }

    /** Lamps burn in three bells of air on the way down. Once all are lit the altar in the drowned hall opens. */
    static final class Well extends Trial {
        private final List<BlockPos> bells = all("air");
        Well(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); lamps("air", bells); }
        @Override String name() { return "well"; }
        @Override void restore() { for (int i = 0; i < bells.size(); i++) bulb(bells.get(i), lit(i)); }
        private void touch(int i) { light(i, bells.get(i)); if (Integer.bitCount(lit()) == bells.size()) win(); }
        @Override void run(List<ServerPlayer> near, long t) {
            if (t % 10 == 0) for (int i = 0; i < bells.size(); i++) { BlockPos b = bells.get(i); if (t % 40 == 0 && l.isLoaded(b)) l.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, b.getX() + .5, b.getY() - 3.5, b.getZ() + .5, 12, .8, .6, .8, .05); for (ServerPlayer p : near) if (flat(p, b) < 1.9 && p.getEyeY() < b.getY() && p.getEyeY() > b.getY() - 2.4) { p.setAirSupply(p.getMaxAirSupply()); if (!won() && !lit(i)) touch(i); } }
        }
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) { int i = bells.indexOf(b); if (i < 0) return false; if (!won() && !lit(i)) touch(i); return true; }
        @Override void open() { for (BlockPos q : span("altar")) if (!l.getBlockState(q).is(Blocks.WATER)) set(q, WATER); }
        @Override public String state() { return "lamps " + Integer.bitCount(lit()) + " of " + bells.size(); }
    }

    /** Broken towers over the sea. A lamp wakes under whoever lands on the next tower; when the last one burns, the shrine opens. */
    static final class Causeway extends Trial {
        private final List<BlockPos> towers = all("tower");
        Causeway(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); lamps("tower", towers); }
        @Override String name() { return "causeway"; }
        @Override void restore() { for (int i = 0; i < towers.size(); i++) bulb(towers.get(i), lit(i)); }
        @Override void run(List<ServerPlayer> near, long t) {
            if (won() || t % 4 != 0) return; int n = Integer.bitCount(lit()); BlockPos b = towers.get(n); if (t % 12 == 0) l.sendParticles(ParticleTypes.END_ROD, b.getX() + .5, b.getY() + 2.5, b.getZ() + .5, 5, .1, 1.4, .1, .01);
            for (ServerPlayer p : near) { if (!p.onGround()) continue; if (on(p, b)) { light(n, b); if (n + 1 == towers.size()) win(); else tell(p, "tower", n + 1, towers.size()); return; } if (t % 40 == 0) for (int i = n + 1; i < towers.size(); i++) if (on(p, towers.get(i))) tell(p, "in_order"); }
        }
        @Override void open() { if (hook("bars.a") != null) for (BlockPos q : span("bars")) set(q, AIR); }
        private static boolean on(ServerPlayer p, BlockPos b) { return flat(p, b) < 3.6 && p.getY() > b.getY() - .1 && p.getY() < b.getY() + 3; }
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) { return towers.contains(b); }
        @Override public String state() { return "towers " + Integer.bitCount(lit()) + " of " + towers.size(); }
    }

    /** The strongroom drains at low water and its hatch falls open. A key fished from the lagoon opens it for good; a pickaxe works as well. */
    static final class Vault extends Trial {
        private static final BlockState LID = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(); private final Tide tide; private final int lo; private long latch; private int[] cells;
        Vault(ServerLevel l, Site i, CompoundTag s, Runnable d) {
            super(l, i, s, d); BlockPos c = at("well"); lo = c.getY() + 4; tide = new Tide(c, r("well"), 0, -999, lo, 20, new int[]{lo, 1100}, new int[]{c.getY() + 11, 2200}); cells = s.getIntArray("cells"); station("lock", at("lock"), () -> lamp(won())); station("latch", at("latch"), () -> lamp(false)); if (hook("rods") != null) station("rods", at("rods"), () -> Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.UP)); if (hook("clue") != null) station("clue", at("clue"), Blocks.WAXED_CHISELED_COPPER::defaultBlockState);
        }
        @Override String name() { return "reef"; }
        /** The hatch is drawn open; its holes are remembered the first time anybody comes. */
        private void learn() {
            BlockPos h = at("hatch"), c = at("well"); int n = 4; IntArrayList o = new IntArrayList(); if (!l.isLoaded(h)) return; double r = r("well"); for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) { BlockPos q = h.offset(x, 0, z); if (Math.hypot(q.getX() - c.getX(), q.getZ() - c.getZ()) < r + .5 && x * x + z * z < 14 && l.getBlockState(q).isAir()) o.add((x + 8) << 4 | z + 8); } cells = o.toIntArray(); s.putIntArray("cells", cells); save();
        }
        @Override void restore() { bulb(at("lock"), won()); }
        boolean hatchOpen(long t) { return won() || tide.level <= lo || t < latch; }
        @Override void run(List<ServerPlayer> near, long t) {
            clock = t; if (t % 100 == 0) for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) if (won() || !near.contains(p)) Vanes.back(p); if (cells.length == 0) { learn(); return; } if (!won() || tide.level > lo) tide.run(t); if (t % 5 != 0) return; boolean open = hatchOpen(t); BlockPos h = at("hatch");
            if (l.isLoaded(h) && l.getBlockState(cell(0)).isAir() != open) { if (!open) for (ServerPlayer p : near) if (flat(p, h) < 4 && Math.abs(p.getY() - h.getY()) < 2.2) return; for (int i = 0; i < cells.length; i++) set(cell(i), open ? AIR : LID); l.playSound(null, h, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 3, .5f); for (ServerPlayer p : near) if (flat(p, h) < 60) tell(p, open ? "low" : "high"); }
            if (open && t % 20 == 0) glow(h, ParticleTypes.GLOW, 6, 1.2);
        }
        private BlockPos cell(int i) { return at("hatch").offset((cells[i] >> 4) - 8, 0, (cells[i] & 15) - 8); }
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
            if (b.equals(at("latch"))) { latch = clock + 200; return true; }
            if (hook("rods") != null && b.equals(at("rods"))) { if (!won()) lend(p); return true; }
            // whoever goes down at low water finds a second key in the wall: the way without fishing
            if (hook("clue") != null && b.equals(at("clue"))) { if (won()) return true; if (p.getInventory().hasAnyMatching(Vault::key)) { tell(p, "enough"); return true; } ItemStack k = key(); if (!p.getInventory().add(k)) { tell(p, "full"); return true; } l.playSound(null, b, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1, .8f); tell(p, "clue"); return true; } if (!b.equals(at("lock"))) return false; if (won()) return true; if (!key(held)) { tell(p, "locked"); return true; } if (!p.isCreative()) held.shrink(1); light(0, b); win(); return true;
        }
        private long clock;
        /** The rack lends one rod at a time; it goes back when its borrower leaves or the vault is open. */
        private void lend(ServerPlayer p) { if (p.getInventory().hasAnyMatching(q -> q.is(Items.FISHING_ROD))) { tell(p, "rod_enough"); return; } if (!p.getInventory().add(Vanes.mark(new ItemStack(Items.FISHING_ROD)))) { tell(p, "full"); return; } l.playSound(null, at("rods"), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 1, 1); tell(p, "rod"); }
        @Override void sleep() { for (ServerPlayer p : l.getServer().getPlayerList().getPlayers()) Vanes.back(p); }
        static boolean key(ItemStack k) { return k.is(Items.TRIPWIRE_HOOK) && k.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains("eo_brine_key"); }
        static ItemStack key() { ItemStack k = new ItemStack(Items.TRIPWIRE_HOOK); CompoundTag t = new CompoundTag(); t.putBoolean("eo_brine_key", true); k.set(DataComponents.CUSTOM_DATA, CustomData.of(t)); k.set(DataComponents.ITEM_NAME, text("reef.key")); k.set(DataComponents.RARITY, Rarity.RARE); k.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true); k.set(DataComponents.MAX_STACK_SIZE, 1); return k; }
        /** One catch in six brings up the key, the eighth at the latest. */
        @Override public ItemStack fished(ServerPlayer p) { if (won() || flat(p, at("fishing")) > r("fishing")) return ItemStack.EMPTY; int n = s.getInt("casts") + 1; boolean got = n >= 8 || l.random.nextInt(6) == 0; s.putInt("casts", got ? 0 : n); save(); return got ? key() : ItemStack.EMPTY; }
        @Override public String state() { return (won() ? "unlocked" : "locked") + ", water " + (tide.level - lo) + " of 7"; }
    }

    /** The garrison rises when somebody enters the court. When it is nearly beaten the captain comes out of the keep; the arms chest opens when the captain falls. */
    static final class Bastion extends Trial {
        private List<Mob> men = List.of(); private int empty; private final List<BlockPos> guns = all("gun");
        Bastion(ServerLevel l, Site i, CompoundTag s, Runnable d) { super(l, i, s, d); if (!guns.isEmpty()) lamps("gun", guns); }
        @Override String name() { return "bastion"; }
        /** Without a garrison the battery is laid to rest instead, gun by gun in the order shown over the door of the keep. A wrong one starts the count again. */
        @Override public boolean use(ServerPlayer p, BlockPos b, ItemStack held) {
            int i = guns.indexOf(b); if (i < 0) return false; if (won() || lit(i)) return true; if (l.getDifficulty() != Difficulty.PEACEFUL) { tell(p, "manned"); return true; } int n = Integer.bitCount(lit());
            if ((int) r("rank" + i) != n) { for (int k = 0; k < guns.size(); k++) bulb(guns.get(k), false); s.putInt("lit", 0); save(); l.playSound(null, b, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, .7f); tell(p, "wrong_gun"); return true; }
            light(i, b); if (n + 1 == guns.size()) win(); else tell(p, "gun", n + 1, guns.size()); return true;
        }
        @Override void restore() { for (int k = 0; k < guns.size(); k++) bulb(guns.get(k), lit(k)); }
        @Override void open() { if (hook("arms.a") != null) for (BlockPos q : span("arms")) set(q, AIR); }
        private int phase() { return s.getInt("phase"); }
        private void phase(int n) { s.putInt("phase", n); save(); }
        /** Six rise for one player, two more for each other one, as many as the court has places. */
        @Override void garrison(List<ServerPlayer> near) {
            if (won()) return; BlockPos c = at("court"); boolean in = false; for (ServerPlayer p : near) in |= flat(p, c) < r("court") - 3 && p.getY() > c.getY() - 9 && !p.isCreative();
            if (l.getDifficulty() == Difficulty.PEACEFUL) { if (guns.isEmpty()) for (ServerPlayer p : near) if (close(p, at("reward"), 4)) win(); return; }
            if (phase() == 0) { if (!in || !l.isLoaded(c)) return; int most = 4 + 2 * Math.max(1, near.size()), up = 0; for (Isle.Place g : guards()) if (!g.arg().equals("captain") && (guns.isEmpty() || up++ < most)) Guardians.stand(l, g.pos(), g.arg(), mark()); phase(1); horn(1); for (ServerPlayer p : near) tell(p, "alarm"); men = alive(); empty = 0; return; }
            men = alive(); if (!in && men.isEmpty()) return;
            if (phase() == 1 && men.size() <= 2 && in) { captain(); phase(2); horn(.7f); for (ServerPlayer p : near) tell(p, "captain"); }
            // the captain can be lost without a fight: it falls off the world, or its chunk was cut short
            else if (phase() == 2 && in) { if (men.stream().noneMatch(m -> m.getTags().contains("eo_captain"))) { if (++empty > 15) { captain(); empty = 0; } } else empty = 0; }
        }
        private void captain() { for (Isle.Place g : guards()) if (g.arg().equals("captain")) Guardians.stand(l, g.pos(), "captain", mark()); men = alive(); }
        private void horn(float pitch) { l.playSound(null, at("court"), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 60, pitch); }
        @Override void run(List<ServerPlayer> near, long t) { if (t % 2 == 0 && phase() > 0 && !won()) Guardians.drive(men, near, t); }
        @Override void slain(LivingEntity e) { if (phase() == 2 && e.getTags().contains("eo_captain")) win(); }
        @Override public String state() { return new String[]{"quiet", "garrison up", "captain out"}[Math.min(2, phase())] + ", " + alive().size() + " standing"; }
    }
}
