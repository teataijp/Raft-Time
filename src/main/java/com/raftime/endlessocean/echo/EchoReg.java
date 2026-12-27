package com.raftime.endlessocean.echo;

import com.raftime.endlessocean.EndlessOcean;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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

    public static void init(IEventBus bus) {
        ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus); bus.addListener(EchoReg::attributes);
        TABS.register("echoes", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.endlessocean.echoes")).icon(() -> new ItemStack(RELICS.values().iterator().next().get())).displayItems((p, o) -> { if (Join.ready()) RELICS.values().forEach(r -> o.accept(r.get())); }).build());
    }
    @SuppressWarnings("unchecked") private static void attributes(EntityAttributeCreationEvent e) { if (Join.ready()) e.put((EntityType<? extends LivingEntity>) (EntityType<?>) ECHO.get(), Heroes.attributes()); }
    /** Operators are told once a session why nobody answers. */
    public static void joined(PlayerEvent.PlayerLoggedInEvent e) { if (!Join.why().isEmpty() && e.getEntity().hasPermissions(2)) e.getEntity().sendSystemMessage(Component.translatable("endlessocean.echo.asleep", Join.why()).withStyle(ChatFormatting.YELLOW)); }

    /** A relic nobody can call from right now. It keeps all it carries. */
    private static final class Asleep extends Item {
        Asleep(Properties p) { super(p); }
        @Override public void appendHoverText(ItemStack s, TooltipContext c, List<Component> out, TooltipFlag f) { out.add(Component.translatable("endlessocean.echo.asleep.relic").withStyle(ChatFormatting.GRAY)); }
    }
}
