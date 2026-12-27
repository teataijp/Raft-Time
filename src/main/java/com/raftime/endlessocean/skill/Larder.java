package com.raftime.endlessocean.skill;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

import java.util.*;

/** Gifts that only mean something to players: food that lasts longer, and wood that wears more slowly. Looked at twice a second. */
final class Larder {
    private Larder() {}
    private static final class Last { float tired; final int[] wear = new int[2]; final Item[] what = new Item[2]; boolean odd; }
    private static final Map<Player, Last> LAST = new WeakHashMap<>();
    static boolean wooden(ItemStack s) { return s.isDamageableItem() && (s.getItem() instanceof ShieldItem || s.getItem() instanceof TieredItem t && t.getTier() == Tiers.WOOD); }
    static void tick(Player p, Harm h) {
        float food = h.stat("hunger"), wood = h.stat("timber"); if (food <= 0 && wood <= 0) { LAST.remove(p); return; }
        Last l = LAST.computeIfAbsent(p, k -> { Last n = new Last(); n.tired = k.getFoodData().getExhaustionLevel(); return n; }); float now = p.getFoodData().getExhaustionLevel();
        if (food > 0 && now > l.tired) { now -= (now - l.tired) * food / 100; p.getFoodData().setExhaustion(now); } l.tired = now;
        for (int i = 0; i < 2; i++) { ItemStack s = p.getItemBySlot(i == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND); int d = s.getDamageValue();
            if (wood > 0 && wooden(s) && l.what[i] == s.getItem() && d > l.wear[i]) { float back = (d - l.wear[i]) * wood / 100 + (l.odd ? 0.5f : 0); int n = (int) back; l.odd = back - n > 0.4; d -= n; s.setDamageValue(d); } l.wear[i] = d; l.what[i] = s.getItem(); }
    }
}
