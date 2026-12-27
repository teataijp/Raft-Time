package com.raftime.endlessocean.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.raftime.endlessocean.*;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.*;
import net.neoforged.neoforge.registries.*;

import java.util.function.Supplier;

/** Gold coins in chests: those on islands, in wrecks, and in the structures of the game and of other mods. What a trial pays is fixed and stays as it is. */
public final class CoinLoot extends LootModifier {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, EndlessOcean.ID);
    public static final Supplier<MapCodec<CoinLoot>> TYPE = TYPES.register("coins", () -> RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, CoinLoot::new)));
    public CoinLoot(LootItemCondition[] c) { super(c); }
    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return TYPE.get(); }

    /** Chests go by the name of their table, as every mod keeps to: chests/ somewhere at the start of a folder. */
    public static boolean holds(ResourceLocation t) {
        if (t == null) return false; String p = t.getPath(); if (!p.startsWith("chests/") && !p.contains("/chests/") && !p.startsWith("chest/") || p.contains("dispenser")) return false;
        return !t.getNamespace().equals(EndlessOcean.ID) || !p.startsWith("chests/temple/");
    }
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext c) {
        if (!holds(c.getQueriedLootTableId()) || c.getRandom().nextDouble() >= EOConfig.COIN_CHANCE.get()) return loot; int a = EOConfig.COIN_MIN.get(), b = Math.max(a, EOConfig.COIN_MAX.get());
        loot.add(new ItemStack(Reg.GOLD_COIN.get(), a + c.getRandom().nextInt(b - a + 1))); return loot;
    }
}
