package com.raftime.endlessocean.echo;

import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.ChatFormatting;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.registries.*;

import java.util.*;
import java.util.function.Supplier;

/** The sixty relics and the creature. Both are always registered, with or without Echo Warrior, because a world forgets what it does not know. */
public final class EchoReg {
    private EchoReg() {}
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(EndlessOcean.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, EndlessOcean.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EndlessOcean.ID);
    public static final Map<String, Supplier<Item>> RELICS = new LinkedHashMap<>();
    static { for (Cast.Hero h : Cast.ALL) RELICS.put(h.id(), ITEMS.register(h.id() + "_relic", () -> Join.ready() ? Heroes.relic(new Item.Properties().stacksTo(1), h) : new Asleep(new Item.Properties().stacksTo(1)))); }
    public static final Supplier<EntityType<Entity>> ECHO = ENTITIES.register("pirate_echo", () -> EntityType.Builder.<Entity>of((t, l) -> Join.ready() ? Heroes.make(t, l) : new SleepingEcho(t, l), Join.ready() ? MobCategory.CREATURE : MobCategory.MISC).sized(0.75f, 1.95f).eyeHeight(1.7f).clientTrackingRange(10).build("endlessocean:pirate_echo"));

    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS = DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, EndlessOcean.ID);
    static final Supplier<LootItemFunctionType<AnyEcho>> ANY = FUNCTIONS.register("any_echo", () -> new LootItemFunctionType<>(AnyEcho.CODEC));

    private static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.loot.IGlobalLootModifier>> MODIFIERS = DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, EndlessOcean.ID);
    static { MODIFIERS.register("dug_echo", () -> DugEcho.CODEC); }

    public static void init(IEventBus bus) {
        MODIFIERS.register(bus); bus.addListener(People::register); net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(People.class); FUNCTIONS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus); bus.addListener(EchoReg::attributes);
        TABS.register("echoes", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.endlessocean.echoes")).icon(() -> new ItemStack(RELICS.values().iterator().next().get())).displayItems((p, o) -> { if (Join.ready()) RELICS.values().forEach(r -> o.accept(r.get())); }).build());
    }
    @SuppressWarnings("unchecked") private static void attributes(EntityAttributeCreationEvent e) { if (Join.ready()) e.put((EntityType<? extends LivingEntity>) (EntityType<?>) ECHO.get(), Heroes.attributes()); }
    /** Operators are told once a session why nobody answers. */
    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent e) { if (!Join.why().isEmpty() && e.getEntity().hasPermissions(2)) e.getEntity().sendSystemMessage(Component.translatable("endlessocean.echo.asleep", Join.why()).withStyle(ChatFormatting.YELLOW)); }

    /** Whose relic it is and what lies in it, under the lines of the mod. */
    @SubscribeEvent public static void words(ItemTooltipEvent e) {
        if (!(BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()) instanceof ResourceLocation k) || !k.getNamespace().equals(EndlessOcean.ID) || !k.getPath().endsWith("_relic")) return; Cast.Hero h = Cast.of(k.getPath().substring(0, k.getPath().length() - 6)); if (h == null) return;
        List<Component> out = e.getToolTip(); int at = Math.min(1, out.size()); out.add(at, Component.translatable("item.endlessocean." + h.id() + "_relic.keepsake").withStyle(ChatFormatting.DARK_AQUA)); out.add(at, Component.translatable("endlessocean.echo." + h.id() + ".title").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
    /** /echoes give all|name [player] */
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("echoes").requires(s -> s.hasPermission(2)).then(Commands.literal("give").then(Commands.argument("who", StringArgumentType.word()).suggests((c, b) -> { b.suggest("all"); RELICS.keySet().stream().filter(k -> k.startsWith(b.getRemainingLowerCase())).forEach(b::suggest); return b.buildFuture(); })
            .executes(c -> give(c.getSource(), StringArgumentType.getString(c, "who"), c.getSource().getPlayerOrException())).then(Commands.argument("player", EntityArgument.player()).executes(c -> give(c.getSource(), StringArgumentType.getString(c, "who"), EntityArgument.getPlayer(c, "player")))))));
    }
    private static int give(CommandSourceStack s, String who, ServerPlayer p) {
        List<Supplier<Item>> l = who.equals("all") ? List.copyOf(RELICS.values()) : RELICS.containsKey(who) ? List.of(RELICS.get(who)) : List.of(); if (l.isEmpty()) { s.sendFailure(Component.translatable("endlessocean.echo.unknown")); return 0; }
        for (Supplier<Item> i : l) { ItemStack r = new ItemStack(i.get()); if (!p.getInventory().add(r)) p.drop(r, false); } s.sendSuccess(() -> Component.translatable("endlessocean.echo.given", l.size(), p.getDisplayName()), true); return l.size();
    }

    /** A relic nobody can call from right now. It keeps all it carries. */
    private static final class Asleep extends Item {
        Asleep(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("endlessocean.echo.asleep.relic").withStyle(ChatFormatting.GRAY)); }
    }
}
