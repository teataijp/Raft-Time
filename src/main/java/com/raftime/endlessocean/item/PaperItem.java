package com.raftime.endlessocean.item;

import com.raftime.endlessocean.ship.Upgrades;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

import java.util.List;

/** A paper that makes a ship better once it lies in her "Ship upgrades". What it brings depends on how many there are, so that is said there. */
public class PaperItem extends Item {
    public final Upgrades.Kind kind;
    public PaperItem(Upgrades.Kind kind, Properties p) { super(p); this.kind = kind; }
    @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("endlessocean.upgrade." + kind.id + ".desc").withStyle(ChatFormatting.GRAY)); t.add(Component.translatable("endlessocean.upgrade.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
