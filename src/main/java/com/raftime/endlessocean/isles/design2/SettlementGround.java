package com.raftime.endlessocean.isles.design2;

import com.raftime.endlessocean.isles.build.*;

/** Not an island for players: one village of each setting side by side. It only exists in worlds started with -Dendlessocean.settletest=true. */
public final class SettlementGround implements Blueprint {
    public static double x(Setting k) { return -225 + 150 * (k.ordinal() % 4); }
    public static double z(Setting k) { return -75 + 150 * (k.ordinal() / 4); }
    @Override public Volume build(long seed) {
        Volume I = new Volume(600, 110, seed, 22); I.pal = "test"; I.temp = 0; I.humid = 0; for (Setting k : Setting.values()) SampleVillage.ground(I, x(k), z(k), 75, k, seed + k.ordinal()); I.flood();
        for (Setting k : Setting.values()) SampleVillage.village(I, x(k), z(k), k, seed + k.ordinal(), House.Wear.LIVED, ""); return I;
    }
}
