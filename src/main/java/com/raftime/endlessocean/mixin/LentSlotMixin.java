package com.raftime.endlessocean.mixin;

import com.raftime.endlessocean.crew.Berths;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While somebody looks at an Echo from the ship menu, their offhand slot answers with the summoner in the berth. What really lies in the offhand stays where it is. */
@Mixin(Inventory.class)
public abstract class LentSlotMixin {
    @Shadow @Final public Player player;
    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true)
    private void eo$lent(int slot, CallbackInfoReturnable<ItemStack> c) { if (slot == Inventory.SLOT_OFFHAND && Berths.lending()) { ItemStack s = Berths.lent(player); if (s != null) c.setReturnValue(s); } }
}
