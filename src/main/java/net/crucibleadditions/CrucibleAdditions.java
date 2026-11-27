package net.crucibleadditions;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
 * Thaumaturge Crucible Additions: two crucible foci, an anode and a cathode, on opposite walls of Thaumaturge's crucible. Each
 * holds one primal vis crystal that works as a battery for the crucible ({@link Effects}); a wand burns a matching pair of crystals at once for a
 * stronger effect ({@link Invocations}).
 */
@Mod(CrucibleAdditions.MOD_ID)
public final class CrucibleAdditions {
    public static final String MOD_ID = "crucibleadditions";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    public static final DeferredBlock<FocusBlock> CRUCIBLE_FOCUS = BLOCKS.register("crucible_focus", () -> new FocusBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion()
                    .requiresCorrectToolForDrops().lightLevel(state -> 3)));
    public static final DeferredItem<BlockItem> CRUCIBLE_FOCUS_ITEM = ITEMS.register("crucible_focus",
            () -> new BlockItem(CRUCIBLE_FOCUS.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                    lines.add(Component.translatable("tooltip.crucibleadditions.crucible_focus").withStyle(ChatFormatting.GRAY));
                }
            });
    public static final DeferredItem<Item> VICTUS_SOUP = ITEMS.register("victus_soup", () -> new Item(new Item.Properties().stacksTo(1)
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F)
                    .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 160, 1), 1.0F)
                    .usingConvertsTo(Items.BOWL).build())));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FocusBlockEntity>> FOCUS = BLOCK_ENTITIES.register("crucible_focus",
            () -> BlockEntityType.Builder.of(FocusBlockEntity::new, CRUCIBLE_FOCUS.get()).build(null));

    private static final ResourceKey<CreativeModeTab> THAUMATURGE_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "thaumaturge"));

    public CrucibleAdditions(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey().equals(THAUMATURGE_TAB)) {
                event.accept(CRUCIBLE_FOCUS_ITEM);
                event.accept(VICTUS_SOUP);
            }
        });
        Effects.register(NeoForge.EVENT_BUS);
        Invocations.register(NeoForge.EVENT_BUS);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
