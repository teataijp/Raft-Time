package com.raftime.endlessocean.ship;

import com.raftime.endlessocean.Reg;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.WeaponKind;
import com.raftime.endlessocean.item.*;
import com.raftime.endlessocean.ocean.Ocean;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

import java.util.*;
import java.util.function.Predicate;

/**
 * Everything a crew member that is not a player needs aboard: find work, do it, and find the enemy. Server side only.
 * Block positions are always those of the ship's own blocks; world() turns them into a place to walk or shoot to.
 */
public final class Crew {
    private Crew() {}

    // ---------------------------------------------------------------- places

    public static Vec3 world(ServerLevel l, BlockPos p) { return Ships.worldCenter(l, p); }
    /** Where somebody's feet stand on the ship, in its own blocks, or null when they are not on it. */
    public static Vec3 local(ServerLevel l, Vessel v, Entity e) { SubLevel s = v.sub(l); return s == null || Ships.under(e) != s ? null : Ships.toLocal(s.logicalPose(), e.position()); }
    /** Free standing room on deck, nearest first to a point of the world. The result holds the blocks where the feet go. */
    public static List<BlockPos> deck(ServerLevel l, Vessel v, Vec3 near, int most) {
        SubLevel s = v.sub(l); if (s == null) return List.of(); HullProfile p = Ships.profile(s); Vec3 c = Ships.toLocal(s.logicalPose(), near); List<BlockPos> out = new ArrayList<>(); var b = s.getPlot().getBoundingBox();
        for (int x = 0; x < p.sizeX; x++) for (int z = 0; z < p.sizeZ; z++) {
            if (!p.covers(p.minX + x + 0.5, p.minZ + z + 0.5)) continue;
            for (int y = b.maxY() + 1; y > b.minY(); y--) { BlockPos q = new BlockPos(p.minX + x, y, p.minZ + z); if (ShipSpots.standable(l, q) && !(p.flood > y + 0.5)) out.add(q); }
        }
        out.sort(Comparator.comparingDouble(q -> q.getBottomCenter().distanceToSqr(c))); return out.size() > most ? new ArrayList<>(out.subList(0, most)) : out;
    }
    /** Puts an entity on a ship, on the deck spot nearest to where it is now. Also moves it from one ship to another. */
    public static boolean transfer(ServerLevel l, Entity e, Vessel to) { List<BlockPos> spot = deck(l, to, e.position(), 1); return !spot.isEmpty() && transfer(l, e, to, spot.get(0)); }
    public static boolean transfer(ServerLevel l, Entity e, Vessel to, BlockPos feet) {
        SubLevel s = to.sub(l); if (s == null || e.level() != l) return false;
        if (e instanceof ServerPlayer p) { ShipSpots.put(p, s, feet.getBottomCenter()); return true; }
        Vec3 w = Ships.toWorld(s.logicalPose(), feet.getBottomCenter()); e.stopRiding(); e.setDeltaMovement(Vec3.ZERO); e.fallDistance = 0; e.moveTo(w.x, w.y + 0.08, w.z, e.getYRot(), e.getXRot()); e.hurtMarked = true; return true;
    }

    // ---------------------------------------------------------------- weapons

    /** A weapon aboard. loaded: a round is in it; ready: it can be fired now; free: nobody works it. */
    public record Weapon(BlockPos pos, WeaponKind kind, boolean loaded, boolean ready, boolean free) {}
    public static List<Weapon> weapons(ServerLevel l, Vessel v) {
        List<Weapon> out = new ArrayList<>();
        for (BlockPos p : v.weapons) if (l.getBlockEntity(p) instanceof WeaponBlockEntity w) out.add(new Weapon(p, w.kind(), !w.loaded.isEmpty(), w.ready(l.getGameTime()), !ShipControl.taken(l, p)));
        return out;
    }
    public static List<Weapon> freeWeapons(ServerLevel l, Vessel v) { return weapons(l, v).stream().filter(Weapon::free).toList(); }
    /** Takes a weapon or wheel for two seconds; repeat it at least that often to keep the place. False when it is taken. Players may always take over. */
    public static boolean claim(ServerLevel l, BlockPos pos, Entity who) { return ShipControl.claim(l, pos, who); }
    /** Loads one fitting round out of the ship's chests. The weapon is ready after its usual reload time. */
    public static boolean load(ServerLevel l, Vessel v, BlockPos weapon) {
        if (!(l.getBlockEntity(weapon) instanceof WeaponBlockEntity w) || !w.loaded.isEmpty()) return false;
        ItemStack round = take(l, v, s -> s.getItem() instanceof AmmoItem a && a.type.weapon == w.kind(), 1);
        return !round.isEmpty() && w.seat(l, round);
    }
    /** Fires a loaded weapon at a point of the world; it leads for gravity, not for the target's way. False when it cannot fire there or not yet. */
    public static boolean fire(ServerLevel l, BlockPos weapon, LivingEntity gunner, Vec3 target) { return l.getBlockEntity(weapon) instanceof WeaponBlockEntity w && w.fireAt(l, gunner, target); }
    /** Whether a point is within the reach and the arc of a weapon. */
    public static boolean covers(ServerLevel l, BlockPos weapon, Vec3 target) {
        if (!(l.getBlockEntity(weapon) instanceof WeaponBlockEntity w)) return false; Vec3 a = w.lead(l, target); double up = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, a.y))));
        return target.distanceTo(world(l, weapon)) < w.kind().range * 0.9 && up > w.kind().down && up < w.kind().up;
    }

    // ---------------------------------------------------------------- stores

    /** Chests, barrels and other containers aboard. */
    public static List<BlockPos> chests(Vessel v) { return List.copyOf(v.chests); }
    /** Null for a chest whose treasure nobody has opened yet: crews leave those alone. */
    private static Container open(ServerLevel l, BlockPos p) { return l.getBlockEntity(p) instanceof Container c && !(c instanceof RandomizableContainer r && r.getLootTable() != null) ? c : null; }
    /** Takes up to n matching items of one kind out of the ship's chests. */
    public static ItemStack take(ServerLevel l, Vessel v, Predicate<ItemStack> what, int n) {
        ItemStack got = ItemStack.EMPTY;
        for (BlockPos p : v.chests) {
            Container c = open(l, p); if (c == null) continue;
            for (int i = 0; i < c.getContainerSize() && got.getCount() < n; i++) {
                ItemStack s = c.getItem(i); if (s.isEmpty() || !what.test(s) || !got.isEmpty() && !ItemStack.isSameItemSameComponents(s, got)) continue;
                ItemStack part = c.removeItem(i, n - got.getCount()); if (got.isEmpty()) got = part; else got.grow(part.getCount()); c.setChanged();
            }
        }
        return got;
    }
    public static int count(ServerLevel l, Vessel v, Predicate<ItemStack> what) { int n = 0; for (BlockPos p : v.chests) { Container c = open(l, p); if (c != null) for (int i = 0; i < c.getContainerSize(); i++) if (what.test(c.getItem(i))) n += c.getItem(i).getCount(); } return n; }
    /** Puts a stack away in the first chest with room. What does not fit is dropped on deck. */
    public static void put(ServerLevel l, Vessel v, ItemStack s) {
        for (BlockPos p : v.chests) {
            Container c = open(l, p); if (c == null) continue;
            for (int i = 0; i < c.getContainerSize() && !s.isEmpty(); i++) {
                ItemStack in = c.getItem(i); if (!c.canPlaceItem(i, s)) continue;
                if (in.isEmpty()) { c.setItem(i, s.split(Math.min(s.getMaxStackSize(), c.getMaxStackSize()))); c.setChanged(); }
                else if (ItemStack.isSameItemSameComponents(in, s)) { int m = Math.min(s.getCount(), in.getMaxStackSize() - in.getCount()); if (m > 0) { in.grow(m); s.shrink(m); c.setChanged(); } }
            }
        }
        SubLevel b = v.sub(l); if (!s.isEmpty() && b != null) { Vec3 w = world(l, v.heart(b)); Containers.dropItemStack(l, w.x, w.y + 1, w.z, s); }
    }

    // ---------------------------------------------------------------- repairs

    /** A damaged block with what is left of it. */
    public record Worn(BlockPos pos, float hp, float max) {}
    /** Damaged blocks, worst first. */
    public static List<Worn> damaged(ServerLevel l, Vessel v) {
        List<Worn> out = new ArrayList<>(); for (long k : v.damage.keySet().toLongArray()) { BlockPos p = BlockPos.of(k); BlockState s = l.getBlockState(p); if (!s.isAir()) out.add(new Worn(p, ShipDurability.hp(l, p), ShipDurability.maxHp(v, s))); }
        out.sort(Comparator.comparingDouble(w -> w.hp / w.max)); return out;
    }
    /** Missing hull blocks that let the sea in, deepest first. */
    public static List<BlockPos> holes(Vessel v) { List<BlockPos> out = new ArrayList<>(); for (long h : v.holes) out.add(BlockPos.of(h)); out.sort(Comparator.comparingInt(BlockPos::getY)); return out; }
    /** One hammer blow with matching material from the ship's chests: a quarter of the block, at least 25 points. */
    public static boolean repair(ServerLevel l, Vessel v, BlockPos p) {
        BlockState s = l.getBlockState(p); if (s.isAir() || v.worn(p) <= 0 || take(l, v, RepairHammerItem.material(s), 1).isEmpty()) return false;
        hammer(l, p, s); return ShipDurability.repair(l, p, Math.max(25, ShipDurability.maxHp(Fleet.at(l, p), s) / 4));
    }
    /** Closes a hole with planks or foundations from the ship's chests. */
    public static boolean patch(ServerLevel l, Vessel v, BlockPos hole) {
        if (!v.holes.contains(hole.asLong()) || l.getBlockState(hole).blocksMotion()) return false;
        ItemStack got = take(l, v, s -> s.is(net.minecraft.tags.ItemTags.PLANKS) || s.is(Reg.FOUNDATION.asItem()) || s.is(Reg.REINFORCED_FOUNDATION.asItem()), 1);
        if (!(got.getItem() instanceof BlockItem b)) return false;
        BlockState s = b.getBlock().defaultBlockState(); l.setBlock(hole, s, 3); hammer(l, hole, s); return true;
    }
    private static void hammer(ServerLevel l, BlockPos p, BlockState s) {
        Vec3 w = world(l, p); l.playSound(null, w.x, w.y, w.z, Reg.SOUND_HAMMER.get(), SoundSource.NEUTRAL, 0.7f, 0.9f + l.random.nextFloat() * 0.2f);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), w.x, w.y + 0.5, w.z, 8, 0.3, 0.1, 0.3, 0.05);
    }

    // ---------------------------------------------------------------- the enemy

    /** Ships to fire on within reach, nearest first. Ghosts are given no ship that lies without its people. */
    public static List<Vessel> enemies(ServerLevel l, Vessel v, double reach) { return Fleet.of(l).near(l, v.at, reach).stream().filter(o -> o != v && Diplomacy.hostile(l, v, o) && Diplomacy.mayAttack(v, o)).toList(); }
    /** Living things aboard that pass a test, such as intruders. */
    public static List<LivingEntity> aboard(ServerLevel l, Vessel v, Predicate<LivingEntity> who) {
        SubLevel s = v.sub(l); if (s == null) return List.of(); var b = s.boundingBox();
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).inflate(1, 3, 1), e -> e.isAlive() && who.test(e) && Ships.under(e) == s);
    }
    /** Gap between two hulls in blocks, 0 when they touch: how far a boarder has to jump. */
    public static double gap(ServerLevel l, Vessel a, Vessel b) {
        SubLevel s = a.sub(l), t = b.sub(l); if (s == null || t == null) return Double.MAX_VALUE; var x = s.boundingBox(); var y = t.boundingBox();
        return Math.hypot(Math.max(0, Math.max(x.minX() - y.maxX(), y.minX() - x.maxX())), Math.max(0, Math.max(x.minZ() - y.maxZ(), y.minZ() - x.maxZ())));
    }
    /** A good spot to aim at on a ship: the middle of its hull at the water line, where holes hurt most. */
    public static Vec3 aimAt(ServerLevel l, Vessel v) {
        SubLevel s = v.sub(l); if (s == null) return v.at; var b = s.boundingBox(); double sea = Ocean.of(l).surfaceNear(l, v.at.x, v.at.y, v.at.z);
        return new Vec3((b.minX() + b.maxX()) / 2, sea < -1e6 ? v.at.y : Math.max(b.minY() + 0.4, sea - 0.2), (b.minZ() + b.maxZ()) / 2);
    }
}
