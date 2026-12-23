package com.raftime.endlessocean;

import com.mojang.serialization.MapCodec;
import com.raftime.endlessocean.block.*;
import com.raftime.endlessocean.combat.*;
import com.raftime.endlessocean.entity.*;
import com.raftime.endlessocean.item.*;
import com.raftime.endlessocean.session.*;
import com.raftime.endlessocean.world.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

import java.util.*;
import java.util.function.Supplier;

public final class Reg {
    private Reg() {}
    private static final String ID = EndlessOcean.ID;
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final DeferredRegister<LootItemConditionType> CONDITIONS = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ID);
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, ID);
    public static final ResourceKey<DamageType> SHIP_WEAPON = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ID, "ship_weapon"));

    private static BlockBehaviour.Properties wood(float h) { return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(h, 3).sound(SoundType.WOOD).ignitedByLava(); }
    private static BlockBehaviour.Properties metal(float h) { return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(h, 6).sound(SoundType.METAL).noOcclusion(); }

    private static <T extends Block> DeferredBlock<T> block(String n, Supplier<T> s) { DeferredBlock<T> b = BLOCKS.register(n, s); ITEMS.registerSimpleBlockItem(b); return b; }

    public static final DeferredBlock<RaftCoreBlock> RAFT_CORE = block("raft_core", () -> new RaftCoreBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1, 3_600_000).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK).noLootTable()));
    public static final DeferredBlock<Block> FOUNDATION = block("foundation", () -> new Block(wood(2)));
    public static final DeferredBlock<Block> REINFORCED_FOUNDATION = block("reinforced_foundation", () -> new Block(wood(4)));
    public static final DeferredBlock<SailBlock> SAIL = block("sail", () -> new SailBlock(wood(1.5f).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<ShipWheelBlock> WHEEL = block("ship_wheel", () -> new ShipWheelBlock(wood(1.5f).noOcclusion()));
    public static final DeferredBlock<RudderBlock> RUDDER = block("rudder", () -> new RudderBlock(wood(2).noOcclusion()));
    public static final DeferredBlock<AnchorWinchBlock> ANCHOR_WINCH = block("anchor", () -> new AnchorWinchBlock(metal(2.5f)));
    public static final DeferredBlock<CollectionNetBlock> NET = block("collection_net", () -> new CollectionNetBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.8f).sound(SoundType.WOOL).noOcclusion()));
    public static final DeferredBlock<Block> ROPE_COIL = block("rope_coil", () -> new RopeCoilBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.5f).sound(SoundType.WOOL).noOcclusion()));
    public static final DeferredBlock<WeaponBlock> CANNON = block("cannon", () -> new WeaponBlock(metal(3), WeaponKind.CANNON));
    public static final DeferredBlock<WeaponBlock> HARPOON_LAUNCHER = block("harpoon_launcher", () -> new WeaponBlock(metal(3), WeaponKind.HARPOON));
    public static final DeferredBlock<WeaponBlock> BALLISTA = block("ballista", () -> new WeaponBlock(wood(2.5f).noOcclusion(), WeaponKind.BALLISTA));

    public static final class RopeCoilBlock extends Block {
        private static final net.minecraft.world.phys.shapes.VoxelShape S = Block.box(2, 0, 2, 14, 6, 14);
        public RopeCoilBlock(Properties p) { super(p); }
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.BlockGetter l, net.minecraft.core.BlockPos p, net.minecraft.world.phys.shapes.CollisionContext c) { return S; }
    }

    public static final DeferredItem<HookItem> WOODEN_HOOK = ITEMS.register("wooden_hook", () -> new HookItem(0, new Item.Properties().durability(180)));
    public static final DeferredItem<HookItem> IRON_HOOK = ITEMS.register("iron_hook", () -> new HookItem(1, new Item.Properties().durability(500)));
    public static final DeferredItem<HookItem> DIAMOND_HOOK = ITEMS.register("diamond_hook", () -> new HookItem(2, new Item.Properties().durability(1600)));
    public static final DeferredItem<PaddleItem> PADDLE = ITEMS.register("paddle", () -> new PaddleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<RepairHammerItem> HAMMER = ITEMS.register("repair_hammer", () -> new RepairHammerItem(new Item.Properties().durability(600)));
    public static final DeferredItem<TidalHeartItem> TIDAL_HEART = ITEMS.register("tidal_heart", () -> new TidalHeartItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<Item> ROPE = ITEMS.registerSimpleItem("rope");
    public static final Map<AmmoType, DeferredItem<AmmoItem>> AMMO = new EnumMap<>(AmmoType.class);
    static {
        String[] n = {"cannonball", "explosive_round", "incendiary_round", "scatter_round", "harpoon", "reinforced_harpoon", "bolt", "piercing_bolt", "explosive_bolt"};
        for (AmmoType a : AmmoType.values()) AMMO.put(a, ITEMS.register(n[a.ordinal()], () -> new AmmoItem(a, new Item.Properties())));
    }

    @SuppressWarnings("DataFlowIssue") private static <T extends net.minecraft.world.level.block.entity.BlockEntity> Supplier<BlockEntityType<T>> be(String n, BlockEntityType.BlockEntitySupplier<T> f, Supplier<Block[]> b) { return BES.register(n, () -> BlockEntityType.Builder.of(f, b.get()).build(null)); }
    public static final Supplier<BlockEntityType<RaftCoreBlockEntity>> CORE_BE = be("raft_core", RaftCoreBlockEntity::new, () -> new Block[]{RAFT_CORE.get()});
    public static final Supplier<BlockEntityType<SailBlockEntity>> SAIL_BE = be("sail", SailBlockEntity::new, () -> new Block[]{SAIL.get()});
    public static final Supplier<BlockEntityType<PartBlockEntity>> WHEEL_BE = be("ship_wheel", PartBlockEntity::new, () -> new Block[]{WHEEL.get()});
    public static final Supplier<BlockEntityType<RudderBlockEntity>> RUDDER_BE = be("rudder", RudderBlockEntity::new, () -> new Block[]{RUDDER.get()});
    public static final Supplier<BlockEntityType<AnchorWinchBlockEntity>> WINCH_BE = be("anchor", AnchorWinchBlockEntity::new, () -> new Block[]{ANCHOR_WINCH.get()});
    public static final Supplier<BlockEntityType<WeaponBlockEntity>> WEAPON_BE = be("weapon", WeaponBlockEntity::new, () -> new Block[]{CANNON.get(), HARPOON_LAUNCHER.get(), BALLISTA.get()});

    private static <T extends Entity> Supplier<EntityType<T>> entity(String n, EntityType.EntityFactory<T> f, float w, float h, int range, int interval) {
        return ENTITIES.register(n, () -> EntityType.Builder.of(f, MobCategory.MISC).sized(w, h).clientTrackingRange(range).updateInterval(interval).fireImmune().build(ID + ":" + n));
    }
    public static final Supplier<EntityType<FloatingContainer>> CONTAINER = entity("floating_container", FloatingContainer::new, 0.95f, 0.95f, 8, 2);
    public static final Supplier<EntityType<DebrisEntity>> DEBRIS = entity("debris", DebrisEntity::new, 0.8f, 0.45f, 8, 2);
    public static final Supplier<EntityType<HookEntity>> HOOK = entity("hook", HookEntity::new, 0.3f, 0.3f, 8, 1);
    public static final Supplier<EntityType<ShipProjectile>> PROJECTILE = entity("ship_projectile", ShipProjectile::new, 0.4f, 0.4f, 12, 1);
    public static final Supplier<EntityType<RiftEntity>> RIFT = entity("rift", RiftEntity::new, 3f, 3f, 32, 20);

    private static Supplier<SoundEvent> sound(String n) { return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, n))); }
    public static final Supplier<SoundEvent> SOUND_SEA_CALM = sound("sea_calm"), SOUND_SEA_ROUGH = sound("sea_rough"), SOUND_SEA_STORM = sound("sea_storm"), SOUND_SEA_INSIDE = sound("sea_inside"), SOUND_SURF = sound("shore_surf"), SOUND_HULL = sound("hull_wash"), SOUND_UNDERWATER = sound("underwater"),
            SOUND_RAIN_LIGHT = sound("rain_light"), SOUND_RAIN_HEAVY = sound("rain_heavy"), SOUND_RAIN_DECK = sound("rain_deck"), SOUND_RAIN_ROOF = sound("rain_roof"), SOUND_WIND_LOW = sound("wind_low"), SOUND_WIND_HOWL = sound("wind_howl"), SOUND_WIND_INSIDE = sound("wind_inside"),
            SOUND_WAVE_BREAK = sound("wave_break"), SOUND_WAVE_SLAM = sound("wave_slam"), SOUND_GUST = sound("wind_gust"), SOUND_THUNDER_NEAR = sound("thunder_near"), SOUND_THUNDER_MID = sound("thunder_mid"), SOUND_THUNDER_FAR = sound("thunder_far"), SOUND_CHARGE = sound("lightning_charge"),
            SOUND_SAIL_TEAR = sound("sail_tear"), SOUND_BOSS_CALL = sound("boss_call"), SOUND_BITE = sound("boss_bite"), SOUND_ROGUE = sound("rogue_wave"),
            SOUND_SAIL = sound("sail"), SOUND_CHAIN = sound("anchor_chain"), SOUND_PADDLE = sound("paddle"), SOUND_WHEEL = sound("wheel"), SOUND_CANNON = sound("cannon"), SOUND_HARPOON = sound("harpoon"), SOUND_BALLISTA = sound("ballista"), SOUND_RELOAD = sound("reload"),
            SOUND_CRASH = sound("crash"), SOUND_HAMMER = sound("hammer"), SOUND_HOOK_THROW = sound("hook_throw"), SOUND_HOOK_HIT = sound("hook_hit"), SOUND_REEL = sound("reel"), SOUND_NET = sound("net"),
            SOUND_ROAR = sound("boss_roar"), SOUND_WARNING = sound("boss_warning"), SOUND_BIG_SPLASH = sound("boss_splash");

    public static final Supplier<LootItemConditionType> FRAME_ROLL = CONDITIONS.register("frame_roll", () -> new LootItemConditionType(FrameRoll.CODEC));
    public static final Supplier<LootItemConditionType> LEGENDARY_ROLL = CONDITIONS.register("legendary_roll", () -> new LootItemConditionType(LegendaryRoll.CODEC));
    static { GENERATORS.register("ocean", () -> OceanChunkGenerator.CODEC); BIOME_SOURCES.register("ocean", () -> OceanBiomeSource.CODEC); }
    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.endlessocean")).icon(() -> new ItemStack(WHEEL.get()))
            .displayItems((p, o) -> ITEMS.getEntries().forEach(i -> { if (i.get() != RAFT_CORE.asItem()) o.accept(i.get()); })).build());

    static void init(IEventBus b) { for (DeferredRegister<?> r : List.of(BLOCKS, ITEMS, BES, ENTITIES, SOUNDS, TABS, CONDITIONS, GENERATORS, BIOME_SOURCES)) r.register(b); }
}
