package com.raftime.endlessocean.item;

import com.raftime.endlessocean.combat.AmmoType;
import net.minecraft.world.item.Item;

public class AmmoItem extends Item {
    public final AmmoType type;
    public AmmoItem(AmmoType type, Properties p) { super(p); this.type = type; }
}
