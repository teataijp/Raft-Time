package com.raftime.endlessocean.echo;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.*;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.*;

/** Turns a find into the relic of one of our sixty, somebody the finder has never found if there is still anybody. Nothing at all while they sleep. */
public final class AnyEcho extends LootItemConditionalFunction {
    static final MapCodec<AnyEcho> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).apply(i, AnyEcho::new));
    private static final String FOUND = "endlessocean_echoes_found";
    private AnyEcho(List<LootItemCondition> c) { super(c); }
    @Override public LootItemFunctionType<AnyEcho> getType() { return EchoReg.ANY.get(); }
    @Override protected ItemStack run(ItemStack s, LootContext c) { return find(c); }
    static ItemStack find(LootContext c) {
        if (!Join.ready()) return ItemStack.EMPTY; Player p = c.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer q ? q : c.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER); List<String> all = new ArrayList<>(EchoReg.RELICS.keySet()), left = new ArrayList<>(all);
        if (p != null) left.removeAll(known(p)); if (left.isEmpty()) left = all; String who = left.get(c.getRandom().nextInt(left.size())); if (p != null) learn(p, who); return new ItemStack(EchoReg.RELICS.get(who).get());
    }
    /** Whom a player has found, and whose relic they carry. Kept through death. */
    static Set<String> known(Player p) {
        Set<String> out = new HashSet<>(); for (Tag t : p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(FOUND, Tag.TAG_STRING)) out.add(t.getAsString());
        for (ItemStack i : p.getInventory().items) { Cast.Hero h = Heroes.of(i); if (h == null) h = Heroes.inside(i); if (h != null) out.add(h.id()); } return out;
    }
    static void learn(Player p, String who) { CompoundTag all = p.getPersistentData(), keep = all.getCompound(Player.PERSISTED_NBT_TAG); ListTag l = keep.getList(FOUND, Tag.TAG_STRING); if (!l.contains(StringTag.valueOf(who))) l.add(StringTag.valueOf(who)); keep.put(FOUND, l); all.put(Player.PERSISTED_NBT_TAG, keep); }
}
