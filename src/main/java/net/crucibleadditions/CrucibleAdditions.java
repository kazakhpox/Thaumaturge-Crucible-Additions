package net.crucibleadditions;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Thaumaturge Crucible Additions: a red and a blue pole on opposite walls of Thaumaturge's crucible. Each holds one primal vis
 * crystal that works as a battery for the crucible ({@link Effects}); a wand burns a matching pair of crystals at once for a
 * stronger effect ({@link Invocations}).
 */
@Mod(CrucibleAdditions.MOD_ID)
public final class CrucibleAdditions {
    public static final String MOD_ID = "crucibleadditions";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    public static final DeferredBlock<PoleBlock> RED_POLE = BLOCKS.register("red_pole", () -> new PoleBlock(true, poleProperties(MapColor.COLOR_RED)));
    public static final DeferredBlock<PoleBlock> BLUE_POLE = BLOCKS.register("blue_pole", () -> new PoleBlock(false, poleProperties(MapColor.COLOR_BLUE)));
    public static final DeferredItem<BlockItem> RED_POLE_ITEM = ITEMS.registerSimpleBlockItem(RED_POLE);
    public static final DeferredItem<BlockItem> BLUE_POLE_ITEM = ITEMS.registerSimpleBlockItem(BLUE_POLE);
    public static final DeferredItem<Item> VICTUS_SOUP = ITEMS.register("victus_soup", () -> new Item(new Item.Properties().stacksTo(1)
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F)
                    .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 160, 1), 1.0F)
                    .usingConvertsTo(Items.BOWL).build())));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PoleBlockEntity>> POLE = BLOCK_ENTITIES.register("pole",
            () -> BlockEntityType.Builder.of(PoleBlockEntity::new, RED_POLE.get(), BLUE_POLE.get()).build(null));

    private static final ResourceKey<CreativeModeTab> THAUMATURGE_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "thaumaturge"));

    public CrucibleAdditions(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey().equals(THAUMATURGE_TAB)) {
                event.accept(RED_POLE_ITEM);
                event.accept(BLUE_POLE_ITEM);
                event.accept(VICTUS_SOUP);
            }
        });
        Effects.register(NeoForge.EVENT_BUS);
        Invocations.register(NeoForge.EVENT_BUS);
    }

    private static BlockBehaviour.Properties poleProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5F, 6.0F).sound(SoundType.COPPER).noOcclusion()
                .requiresCorrectToolForDrops().lightLevel(state -> 3);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
