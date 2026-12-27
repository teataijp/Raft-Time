package com.raftime.endlessocean.mixin;

import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How far a trade list is scrolled, to find the row of the quest. */
@Mixin(MerchantScreen.class)
public interface MerchantAccess { @Accessor("scrollOff") int endlessocean$scroll(); }
