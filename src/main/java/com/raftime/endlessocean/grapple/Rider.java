package com.raftime.endlessocean.grapple;

import com.raftime.endlessocean.entity.HookEntity;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * A player on a rope. Runs where that player's movement is decided, which is their own game (or a test on the server): it
 * replaces the ordinary movement of the tick while the rope carries them, and for a while after they let go. Speeds in here
 * are those over the ground; what Sable keeps apart as the speed of a deck left behind is folded in.
 */
public final class Rider {
    /** Tells the server how much rope is out, and when it is let go. */
    public interface Word { void send(HookEntity h, double length, boolean over); }
    public final Player p; private final Word word;
    /** Keys, filled in each tick before the player moves. leanX, leanZ is the way they walk, in the world. */
    public boolean reel, out, jump; public double leanX, leanZ;
    /** For the hint and for tests. */
    public int bites, leaps, arrivals;
    private final Swing s = new Swing(); private HookEntity hook, done; private Vec3 was = Vec3.ZERO, ledge = Vec3.ZERO; private boolean jumped, free; private int since, flight, over; private double told;

    public Rider(Player p, Word word) { this.p = p; this.word = word; }
    public boolean riding() { return hook != null; }
    public boolean flying() { return hook == null && free; }
    /** While the rope or the flight after it moves the player, the deck they jumped from has no more say. */
    public boolean carries() { return hook != null && !p.onGround() || free; }
    public double length() { return s.length; }
    public HookEntity hook() { return hook; }

    private Vector3d deck() { return ((LivingEntityMovementExtension) p).sable$getInheritedVelocity(); }
    /** The spot the rope pulls at: the chest, so the hands stay in front of the face. */
    private Vec3 grip() { return p.position().add(0, 1.2 * p.getScale(), 0); }
    private boolean able() { return p.isAlive() && !p.isPassenger() && !p.isSleeping() && !p.isSpectator() && !p.getAbilities().flying; }
    private void take() { Vec3 v = p.getDeltaMovement(); Vector3d d = deck(); s.vx = v.x + d.x; s.vy = v.y + d.y; s.vz = v.z + d.z; d.zero(); }
    private void move() { p.setDeltaMovement(s.vx, s.vy, s.vz); p.move(MoverType.SELF, p.getDeltaMovement()); p.walkAnimation.update(0, 0.3f); }

    /** One tick. True when the player has been moved and the ordinary movement has to stay away. */
    public boolean travel() {
        HookEntity h = p.level().isClientSide ? HookEntity.castBy(p) : HookEntity.of(p); boolean press = jump && !jumped; jumped = jump;
        if (hook != null && (h != hook || !h.held())) { hook = null; free = true; flight = 0; } // the server took it down: the speed stays
        if (hook == null && h != null && h != done && h.held()) bite(h);
        if (hook == null) return free && fly();
        Vec3 a = hook.anchor(); if (a == null || !able()) { let(); return false; }
        Vec3 va = a.subtract(was), g = grip(), v = p.getDeltaMovement(); if (va.lengthSqr() > 9) va = Vec3.ZERO; was = a; since++;
        double d = g.distanceTo(a); boolean ground = p.onGround(), wet = p.isInWater() || p.isInLava(); Swing.Rig k = hook.rig(); s.avx = va.x; s.avy = va.y; s.avz = va.z;
        // in the water the jump key is for swimming
        if (press && !ground && since > 3 && (!wet || reel)) { take(); s.leap(leanX, leanZ); leaps++; let(); return coast(); }
        if (ground && !reel && v.y <= 0) { // on their feet they walk as ever; the rope is paid out and taken in behind them
            s.length = Math.max(d, s.length - 0.25); s.taut = false; s.winding = 0; if (d > k.reach() + 1.5) let(); else tell(); return false;
        }
        if (wet && !reel) { // swimming on a line: it holds, and a ship tows
            if (out) s.length = Math.min(k.reach(), s.length + 0.2);
            if (d > s.length) { Vec3 n = g.subtract(a).scale(1 / d); double away = v.subtract(va).dot(n); p.setDeltaMovement(v.subtract(n.scale(Math.max(0, away) + Math.min(0.5, (d - s.length) * 0.4)))); }
            s.taut = d > s.length; s.winding = 0; tell(); return false;
        }
        take(); if (ground && reel) s.vy = Math.max(s.vy, a.y > g.y - 1 ? 0.36 : 0.14); // off the ground, or it would hold them back
        s.x = g.x; s.y = g.y; s.z = g.z; s.ax = a.x; s.ay = a.y; s.az = a.z; s.step(k, reel, out, leanX, leanZ, wet); move(); tell();
        if (reel && grip().distanceTo(a) < Swing.STOP) arrive(a, va);
        return true;
    }

    private void bite(HookEntity h) {
        Vec3 a = h.anchor(); if (a == null || p.isPassenger() || p.isSleeping() || p.isSpectator()) return;
        if (p.getAbilities().flying) { p.getAbilities().flying = false; p.onUpdateAbilities(); }
        hook = h; free = false; was = a; since = 0; told = -1; bites++; s.taut = false; s.winding = 0;
        // at once a tug towards it
        Vec3 g = grip(), n = a.subtract(g); double d = n.length(); s.length = Math.max(Swing.STOP * 0.6, d - 0.4); n = d < 0.01 ? new Vec3(0, 1, 0) : n.scale(1 / d); double t = 0.2 + h.rig().reel() * 0.35;
        Vec3 v = p.getDeltaMovement(); boolean up = p.onGround(); p.setDeltaMovement(v.x + n.x * t, up ? Math.max(v.y, n.y > -0.2 ? 0.3 : 0.12) + Math.max(0, n.y * t * 0.5) : v.y * (v.y < 0 && n.y > 0 ? 0.6 : 1) + n.y * t, v.z + n.z * t);
    }

    /** Wound in all the way: a last hop, over the edge if there is one. */
    private void arrive(Vec3 a, Vec3 va) {
        Vec3 to = a.subtract(p.position()).multiply(1, 0, 1), v = p.getDeltaMovement(); double d = to.length(); ledge = d < 0.05 ? Vec3.ZERO : to.scale(1 / d); over = 18; arrivals++;
        // as high as it takes to stand on the block that was bitten, whatever the hook's speed
        double hop = Math.max(0.46, 1.08 * Math.sqrt(2 * Swing.GRAVITY * Math.max(0, a.y + 1.1 - p.getY())));
        p.setDeltaMovement(va.x + (v.x - va.x) * 0.5 + ledge.x * 0.1, Mth.clamp(v.y, va.y + hop, va.y + hop + 0.3), va.z + (v.z - va.z) * 0.5 + ledge.z * 0.1); let();
    }

    private void let() { if (hook == null) return; word.send(hook, s.length, true); done = hook; hook = null; free = true; flight = 0; }
    /** A tight rope is told as one of no length: how far it hangs through is all that others need to know. */
    private void tell() { double l = hook.mine = s.taut || s.length - 0.3 < grip().distanceTo(was) ? 0 : s.length; if (Math.abs(told - l) > 0.2 || since % 20 == 0) { told = l; word.send(hook, l, false); } }

    private boolean fly() {
        double h = p.getDeltaMovement().horizontalDistance(); flight++;
        if (over == 0 && (h < 0.27 || p.horizontalCollision) || p.onGround() || !able() || p.isInWater() || p.isInLava() || p.onClimbable() || p.isFallFlying() || flight > 120 || p.hasEffect(MobEffects.SLOW_FALLING) || p.hasEffect(MobEffects.LEVITATION)) { free = false; over = 0; return false; }
        take(); return coast();
    }
    private boolean coast() { double x = leanX, z = leanZ; if (over > 0) { over--; x += ledge.x; z += ledge.z; double m = Math.hypot(x, z); if (m > 1) { x /= m; z /= m; } } s.fly(x, z); move(); return true; }
}
