package com.raftime.endlessocean.combat;

import com.raftime.endlessocean.EOConfig;

public enum WeaponKind {
    CANNON(3.0, 0.045, 80, -15, 45, 14), HARPOON(2.4, 0.03, 60, -30, 50, 4), BALLISTA(4.2, 0.012, 120, -20, 80, 3);
    /** Blocks per tick, gravity per tick, range in blocks, elevation limits in degrees, and the kick on the ship (mass times blocks per second). */
    public final double speed, gravity, range, recoil; public final float down, up;
    WeaponKind(double speed, double gravity, double range, float down, float up, double recoil) { this.speed = speed; this.gravity = gravity; this.range = range; this.down = down; this.up = up; this.recoil = recoil; }
    public int reload() { return switch (this) { case CANNON -> EOConfig.CANNON_RELOAD.get(); case HARPOON -> EOConfig.HARPOON_RELOAD.get(); case BALLISTA -> EOConfig.BALLISTA_RELOAD.get(); }; }
    public float damage() { return (float) (double) switch (this) { case CANNON -> EOConfig.CANNON_DMG.get(); case HARPOON -> EOConfig.HARPOON_DMG.get(); case BALLISTA -> EOConfig.BALLISTA_DMG.get(); }; }
}
