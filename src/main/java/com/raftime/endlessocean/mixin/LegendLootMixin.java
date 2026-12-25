package com.raftime.endlessocean.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.raftime.endlessocean.EndlessOcean;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.*;

import java.util.*;

/** Other mods may add to our chests, but a legendary that one of them swapped for something else (gloves for a chestplate, say) is put back. */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class LegendLootMixin {
    @WrapMethod(method = "modifyLoot(Lnet/minecraft/resources/ResourceLocation;Lit/unimi/dsi/fastutil/objects/ObjectArrayList;Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;")
    private static ObjectArrayList<ItemStack> eo$keepLegends(ResourceLocation table, ObjectArrayList<ItemStack> loot, LootContext c, Operation<ObjectArrayList<ItemStack>> op) {
        if (table == null || !table.getNamespace().equals(EndlessOcean.ID)) return op.call(table, loot, c);
        List<ItemStack> ours = loot.stream().filter(LegendLootMixin::eo$legend).map(ItemStack::copy).toList(); ObjectArrayList<ItemStack> out = op.call(table, loot, c); if (ours.isEmpty()) return out;
        List<ItemStack> have = new ArrayList<>(out); for (ItemStack i : ours) { boolean there = false; for (Iterator<ItemStack> q = have.iterator(); q.hasNext(); ) if (ItemStack.isSameItemSameComponents(q.next(), i)) { q.remove(); there = true; break; } if (!there) out.add(i); }
        return out;
    }
    @Unique private static boolean eo$legend(ItemStack i) {
        var n = i.get(DataComponents.ITEM_NAME); return BuiltInRegistries.ITEM.getKey(i.getItem()).toString().equals("endlessocean:tidal_heart") || n != null && n.getContents() instanceof TranslatableContents t && t.getKey().startsWith("endlessocean.legend.");
    }
}
