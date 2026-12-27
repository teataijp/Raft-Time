package com.raftime.endlessocean.echo;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.raftime.endlessocean.EOConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.*;

/**
 * Our relics under the brush: at the dig sites of Echo Warrior, a find that is no relic is now and then the relic of one of ours. The mod's own
 * relics are never replaced, so they stay as likely as before.
 */
public final class DugEcho extends LootModifier {
    static final MapCodec<DugEcho> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, DugEcho::new));
    /** The chance of a relic in each block of the mod's sites, from its own tables: 2520 of 34020. */
    public static final double THEIRS = 2520 / 34020.0;
    public DugEcho(LootItemCondition[] c) { super(c); }
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext c) {
        var k = c.getQueriedLootTableId(); if (k == null || !k.getNamespace().equals("echo_warrior") || !k.getPath().startsWith("archaeology/battlefield_common") || !Join.ready() || loot.size() != 1) return loot;
        String was = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(loot.get(0).getItem()).getPath(); if (was.endsWith("_relic") || c.getRandom().nextDouble() >= EOConfig.DIG_SHARE.get() * THEIRS / (1 - THEIRS)) return loot;
        ItemStack r = AnyEcho.find(c); if (!r.isEmpty()) loot.set(0, r); return loot;
    }
    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
