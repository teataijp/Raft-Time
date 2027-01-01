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

/**
 * Other mods may add to our chests, but a legendary or the sure piece of a temple that one of them swapped for something else (gloves for a chestplate, say) is put back.
 * A piece they only added to (a gem, an affix) stays as they made it, so nothing is ever there twice.
 */
@Mixin(value = CommonHooks.class, remap = false)
public abstract class LegendLootMixin {
    @WrapMethod(method = "modifyLoot(Lnet/minecraft/resources/ResourceLocation;Lit/unimi/dsi/fastutil/objects/ObjectArrayList;Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;")
    private static ObjectArrayList<ItemStack> eo$keepLegends(ResourceLocation table, ObjectArrayList<ItemStack> loot, LootContext c, Operation<ObjectArrayList<ItemStack>> op) {
        // a treasure map that found no treasure is an empty map with a grand name: in our ocean the sea left something else there
        if (com.raftime.endlessocean.isles.Isles.of(c.getLevel()) != null) loot.replaceAll(i -> i.is(net.minecraft.world.item.Items.MAP) && i.get(DataComponents.ITEM_NAME) != null && i.get(DataComponents.ITEM_NAME).getContents() instanceof TranslatableContents t && t.getKey().startsWith("filled_map.") ? new ItemStack(net.minecraft.world.item.Items.NAUTILUS_SHELL, 2) : i);
        if (table == null || !table.getNamespace().equals(EndlessOcean.ID)) return op.call(table, loot, c); boolean temple = table.getPath().startsWith("chests/temple/");
        List<ItemStack> ours = loot.stream().filter(i -> eo$legend(i) != null || temple && i.isDamageableItem() && i.isEnchanted()).map(ItemStack::copy).toList(); ObjectArrayList<ItemStack> out = op.call(table, loot, c); if (ours.isEmpty()) return out;
        List<ItemStack> left = new ArrayList<>(ours); boolean[] taken = new boolean[out.size()];
        for (Iterator<ItemStack> q = left.iterator(); q.hasNext(); ) { ItemStack i = q.next(); for (int k = 0; k < taken.length; k++) if (!taken[k] && ItemStack.isSameItemSameComponents(out.get(k), i)) { taken[k] = true; q.remove(); break; } }
        for (ItemStack i : left) { // changed or gone
            int k = 0; while (k < taken.length && (taken[k] || !out.get(k).is(i.getItem()) || !eo$holds(out.get(k), i))) k++;
            if (k < taken.length) taken[k] = true; else out.add(i);
        }
        return out;
    }
    /** Whether a changed piece still has everything the original had. */
    @Unique private static boolean eo$holds(ItemStack now, ItemStack was) { if (!Objects.equals(eo$legend(now), eo$legend(was))) return false; var e = now.getEnchantments(); for (var x : was.getEnchantments().entrySet()) if (e.getLevel(x.getKey()) < x.getIntValue()) return false; return true; }
    @Unique private static String eo$legend(ItemStack i) {
        if (BuiltInRegistries.ITEM.getKey(i.getItem()).toString().equals("endlessocean:tidal_heart")) return "tidal_heart"; var n = i.get(DataComponents.ITEM_NAME); return n != null && n.getContents() instanceof TranslatableContents t && t.getKey().startsWith("endlessocean.legend.") ? t.getKey() : null;
    }
}
