package com.raftime.endlessocean.crew;

import com.raftime.endlessocean.block.WeaponBlockEntity;
import com.raftime.endlessocean.item.*;
import com.raftime.endlessocean.ship.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** The crew of one ship. Once a second it looks at the ship and gives everyone something to do. */
final class Company {
    final UUID ship; final Map<UUID, Sailor> hands = new LinkedHashMap<>();
    /** The enemy ship pointed out by the owner's team, and whether a party goes over. */
    UUID mark; private long markUntil; private boolean boarding; private int calm;
    /** Players who struck somebody of this ship, until when. */
    private final Map<UUID, Long> angry = new HashMap<>();
    /** Enemy gunners wait until this time before the first shot. */
    long holdFire; private long scarce;

    Company(UUID ship) { this.ship = ship; }
    boolean boards(UUID other) { return other != null && other.equals(mark); }
    boolean angryAt(UUID who, long now) { Long t = angry.get(who); return t != null && t > now; }
    void anger(UUID who, long now) { angry.values().removeIf(t -> t < now); angry.put(who, now + 1200); }

    void order(ServerLevel l, UUID target, boolean board) { mark = target; markUntil = l.getGameTime() + 6000; boarding = board; calm = 0; }
    boolean boarding() { return boarding; }
    /** Everybody back to their own ship. */
    void recall(ServerLevel l) { mark = null; boarding = false; Vessel v = Fleet.of(l).get(ship); if (v == null || !v.loaded(l)) return; for (Sailor s : hands.values()) if (s.here() && !s.on.equals(ship) && !s.leaping()) home(l, v, s); }
    private void home(ServerLevel l, Vessel v, Sailor s) { if (v.sinking) return; if (Crew.world(l, v.heart(v.sub(l))).distanceTo(s.mob.position()) > 40 || !s.leap(l, v)) s.fetch(l, v); }
    private void tell(ServerLevel l, Vessel v, String key, Object... a) { for (ServerPlayer p : l.players()) if (Diplomacy.owns(v, p.getUUID()) && p.position().distanceTo(v.at) < 200) p.displayClientMessage(Component.translatable(key, a), true); }

    void plan(ServerLevel l, Vessel v) {
        if (hands.isEmpty() && mark == null) return;
        boolean mend = v.kind == Vessel.Kind.CREWED && Berths.repairs(l, ship); if (mend) boarding = false; party(l, v);
        List<Sailor> free = new ArrayList<>(); for (Sailor s : hands.values()) if (s.here() && !s.leaping() && s.on.equals(ship)) free.add(s);
        if (free.isEmpty() || v.sinking) return; Deck d = Crews.deck(l, v); Set<BlockPos> taken = new HashSet<>();

        // ---- strangers aboard come first
        List<LivingEntity> foes = Crew.aboard(l, v, e -> Rules.foe(l, v, free.get(0).mob, e) && Sailor.onDeck(l, v, e));
        // told to see to repairs, they turn to them only once there is nothing left to mend
        if (!foes.isEmpty() && !mend) { for (Sailor s : free) fight(s, foes); return; }

        // ---- then holes, as long as there is something to close them with
        long now = l.getGameTime(); int hands = free.size();
        if (v.kind == Vessel.Kind.CREWED && !v.holes.isEmpty() && now > scarce) {
            if (Crew.count(l, v, Company::closes) == 0) scarce = now + 100; else { int n = 0; for (BlockPos h : Crew.holes(v)) { if (n >= (mend ? hands : Math.max(1, (hands + 1) / 2)) || free.isEmpty()) break; BlockPos at = d.near(h, 6, taken);
                // with water in the hold there may be no dry place close by, or none at all: then they work from where they are
                if (at == null) at = d.near(h, 64, taken); if (at == null) at = BlockPos.containing(Ships.toLocal(v.sub(l).logicalPose(), free.get(0).mob.position()).add(0, 0.3, 0)); if (give(l, free, Sailor.Job.PATCH, h, at, taken)) n++; } }
        }
        // ---- the guns
        List<Vessel> prey = mend ? List.of() : prey(l, v);
        if (!prey.isEmpty()) for (Crew.Weapon w : Crew.weapons(l, v)) {
            if (free.isEmpty()) break; Sailor mine = free.stream().filter(s -> s.job == Sailor.Job.GUN && w.pos().equals(s.spot)).findFirst().orElse(null); if (!w.free() && mine == null) continue;
            if (!(l.getBlockEntity(w.pos()) instanceof WeaponBlockEntity be) || !w.loaded() && v.kind != Vessel.Kind.GHOST && Crew.count(l, v, i -> i.getItem() instanceof AmmoItem a && a.type.weapon == w.kind()) == 0) continue;
            Vessel t = null; for (Vessel o : prey) if (Sailor.clear(l, v, w.pos(), Sailor.lead(l, v, o, be))) { t = o; break; } if (t == null) continue;
            BlockPos at = mine != null && mine.stand != null && d.has(mine.stand) ? mine.stand : d.near(w.pos(), 2.5, taken); if (at == null) continue;
            if (mine != null) { mine.prey = t; taken.add(at); mine.order(Sailor.Job.GUN, w.pos(), at, null); free.remove(mine); continue; }
            Sailor s = closest(l, free, w.pos(), Sailor.Job.GUN); s.prey = t; taken.add(at); s.order(Sailor.Job.GUN, w.pos(), at, null); free.remove(s);
        }
        // ---- and worn planks
        if (v.kind == Vessel.Kind.CREWED && !v.damage.isEmpty() && !free.isEmpty()) { int look = 0; for (Crew.Worn b : Crew.damaged(l, v)) { if (free.isEmpty() || ++look > 8) break; if (Crew.count(l, v, RepairHammerItem.material(l.getBlockState(b.pos()))) == 0) continue; BlockPos at = d.near(b.pos(), 5, taken); if (at != null) give(l, free, Sailor.Job.MEND, b.pos(), at, taken); } }
        for (Sailor s : free) if (foes.isEmpty()) rest(l, s, d, taken); else fight(s, foes);
    }
    private static boolean closes(ItemStack s) { return s.is(ItemTags.PLANKS) || s.is(com.raftime.endlessocean.Reg.FOUNDATION.asItem()) || s.is(com.raftime.endlessocean.Reg.REINFORCED_FOUNDATION.asItem()); }
    /** Whoever is at it already stays at it, otherwise the nearest goes, gunners last. */
    private static boolean give(ServerLevel l, List<Sailor> free, Sailor.Job j, BlockPos spot, BlockPos at, Set<BlockPos> taken) {
        Sailor s = null; for (Sailor q : free) if (q.job == j && spot.equals(q.spot)) s = q; if (s == null) { List<Sailor> idle = free.stream().filter(q -> q.job != Sailor.Job.GUN).toList(); s = closest(l, idle.isEmpty() ? free : idle, spot, j); }
        if (s.job == j && spot.equals(s.spot) && s.stand != null && !taken.contains(s.stand)) at = s.stand; taken.add(at); s.order(j, spot, at, null); free.remove(s); return true;
    }
    /** The nearest, but somebody made for the work is worth a walk of a dozen steps. */
    private static Sailor closest(ServerLevel l, List<Sailor> of, BlockPos p, Sailor.Job j) { var w = Crew.world(l, p); return of.stream().min(Comparator.comparingDouble(s -> s.mob.position().distanceTo(w) - 12 * suits(s, j))).orElseThrow(); }
    private static final Map<Sailor.Job, String> DUTY = Map.of(Sailor.Job.GUN, "gunner", Sailor.Job.PATCH, "repairer", Sailor.Job.MEND, "repairer", Sailor.Job.FIGHT, "boarder");
    /** 1 for somebody made for it, 0 for all others. */
    static int suits(Sailor s, Sailor.Job j) { return s.mob instanceof com.raftime.endlessocean.echo.Performer p && p.duty().equals(DUTY.get(j)) ? 1 : 0; }
    private static void fight(Sailor s, List<LivingEntity> foes) { LivingEntity e = foes.stream().min(Comparator.comparingDouble(f -> f.distanceToSqr(s.mob))).orElseThrow(); s.order(Sailor.Job.FIGHT, null, null, e); }
    /** Nothing to do: a while at the rail, by a gun or the wheel, or in the middle of the deck, then somewhere else. */
    private static void rest(ServerLevel l, Sailor s, Deck d, Set<BlockPos> taken) {
        if (d.main.isEmpty()) return; long now = l.getGameTime();
        if (s.job == Sailor.Job.REST && s.stand != null && d.has(s.stand) && !taken.contains(s.stand) && now < s.linger) { taken.add(s.stand); return; }
        BlockPos at = null; Vec3 view = null;
        if (!d.posts.isEmpty() && l.random.nextInt(4) != 0) for (int i = 0; i < 6 && at == null; i++) { Deck.Post p = d.posts.get(l.random.nextInt(d.posts.size())); if (!taken.contains(p.at())) { at = p.at(); view = p.view(); } }
        if (at == null) at = d.main.get(l.random.nextInt(d.main.size()));
        taken.add(at); s.order(Sailor.Job.REST, null, at, null); s.view = view; s.linger = now + 160 + l.random.nextInt(360);
    }

    private List<Vessel> prey(ServerLevel l, Vessel v) {
        if (v.weapons.isEmpty()) return List.of(); List<Vessel> out = new ArrayList<>();
        if (v.kind == Vessel.Kind.GHOST) { Raiders.Raider g = Raiders.of(v.id); Vessel t = g == null || !g.hostile ? null : Fleet.of(l).get(g.prey); if (t != null && t.loaded(l) && Rules.mayFire(l, v, t, true)) out.add(t); return out; }
        for (Vessel o : Fleet.of(l).near(l, v.at, 125)) if (o != v && Rules.mayFire(l, v, o, boards(o.id))) out.add(o);
        out.sort(Comparator.comparing((Vessel o) -> !boards(o.id))); return out;
    }

    // ---------------------------------------------------------------- boarding

    private void party(ServerLevel l, Vessel v) {
        Vessel t = mark == null ? null : Fleet.of(l).get(mark); List<Sailor> over = new ArrayList<>(); for (Sailor s : hands.values()) if (s.here() && !s.leaping() && !s.on.equals(ship)) over.add(s);
        boolean lost = mark != null && (t == null || t.sinking || !t.loaded(l) || t.at.distanceTo(v.at) > 200 || l.getGameTime() > markUntil || !Rules.mayHit(l, v, t));
        if (lost) { if (!over.isEmpty()) tell(l, v, "endlessocean.crew.back"); recall(l); return; }
        if (t == null || !boarding) { for (Sailor s : over) home(l, v, s); return; }
        double gap = Crew.gap(l, v, t); int jump = CrewConfig.JUMP.get();
        if (gap > jump + 5) { if (!over.isEmpty()) { tell(l, v, "endlessocean.crew.apart"); for (Sailor s : over) home(l, v, s); } return; }
        List<Sailor> all = hands.values().stream().filter(Sailor::here).toList(); if (all.isEmpty()) return;
        List<LivingEntity> foes = Crew.aboard(l, t, e -> Rules.foe(l, v, all.get(0).mob, e) && Sailor.onDeck(l, t, e));
        if (foes.isEmpty()) {
            // a head that ducks out of sight for a moment is not the end of a fight
            if (++calm > 4 && !over.isEmpty()) { tell(l, v, "endlessocean.crew.clear"); boarding = false; for (Sailor s : over) home(l, v, s); } else for (Sailor s : over) rest(l, s, Crews.deck(l, t), new HashSet<>()); return;
        }
        calm = 0; for (Sailor s : over) fight(s, foes); if (gap > jump) return;
        // somebody stays with the ship when there are enough hands; ghosts send half
        List<Sailor> home = new ArrayList<>(all); home.removeIf(s -> s.leaping() || !s.on.equals(ship)); int stay = v.kind == Vessel.Kind.GHOST ? (all.size() + 1) / 2 : all.size() > 2 ? 1 : 0;
        home.sort(Comparator.<Sailor>comparingInt(s -> -suits(s, Sailor.Job.FIGHT)).thenComparing(s -> s.job == Sailor.Job.GUN)); for (int i = 0; i < home.size() - stay; i++) home.get(i).leap(l, t);
    }
}
