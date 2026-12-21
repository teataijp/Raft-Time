package com.raftime.endlessocean.combat;

public enum AmmoType {
    IRON_SHOT(WeaponKind.CANNON, 1f), EXPLOSIVE_SHOT(WeaponKind.CANNON, 0.8f), INCENDIARY_SHOT(WeaponKind.CANNON, 0.6f), SCATTER_SHOT(WeaponKind.CANNON, 0.22f),
    HARPOON(WeaponKind.HARPOON, 1f), REINFORCED_HARPOON(WeaponKind.HARPOON, 1.25f),
    BOLT(WeaponKind.BALLISTA, 1f), PIERCING_BOLT(WeaponKind.BALLISTA, 0.9f), EXPLOSIVE_BOLT(WeaponKind.BALLISTA, 0.75f);
    public final WeaponKind weapon; public final float scale;
    AmmoType(WeaponKind w, float s) { weapon = w; scale = s; }
}
