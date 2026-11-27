package net.crucibleadditions;

import java.util.EnumSet;
import java.util.Set;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * Second-order effects: a wand on the crucible, its poles holding the two primals of a compound aspect (one in each), burns both
 * crystals at once, whatever charge is left in them, and some vis from the wand. Vacuos (Aer + Perditio) empties the crucible of
 * its aspects without a breath of flux; Victus (Terra + Aqua) turns its water and aspects into a soup, ladled out with bowls.
 */
public final class Invocations {
    public static final TagKey<Item> WANDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("thaumaturge", "wands"));
    /** Vis the wand pays, of each of the two primals, in centivis. */
    public static final int WAND_COST = 500;
    /** Bowls of soup per bucket of water. */
    public static final int SERVINGS_PER_BUCKET = 8;

    public enum Invocation {
        VACUOS(Primal.AER, Primal.PERDITIO),
        VICTUS(Primal.TERRA, Primal.AQUA);

        public final Set<Primal> pair;
        public final String id;

        Invocation(Primal a, Primal b) {
            pair = EnumSet.of(a, b);
            id = name().toLowerCase(java.util.Locale.ROOT);
        }

        @Nullable
        public static Invocation of(@Nullable Primal a, @Nullable Primal b) {
            if (a == null || b == null || a == b) {
                return null;
            }
            for (Invocation invocation : values()) {
                if (invocation.pair.equals(EnumSet.of(a, b))) {
                    return invocation;
                }
            }
            return null;
        }
    }

    private Invocations() {
    }

    static void register(IEventBus bus) {
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, Invocations::onRightClick);
    }

    private static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!PoleBlock.isCrucible(level.getBlockState(pos))) {
            return;
        }
        Circuit circuit = Circuit.at(level, pos);
        if (circuit == null) {
            return;
        }
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (circuit.red().soup() > 0 && soup(circuit, player, event.getHand(), stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }
        if (!stack.is(WANDS)) {
            return;
        }
        Invocation invocation = Invocation.of(circuit.red().primal(), circuit.blue().primal());
        if (invocation == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!level.isClientSide) {
            invoke(circuit, invocation, player, event.getHand(), stack);
        }
    }

    /** Ladles soup into a bowl, and keeps water out while there is soup. True if the click was the soup's business. */
    private static boolean soup(Circuit circuit, Player player, InteractionHand hand, ItemStack stack) {
        Level level = circuit.level();
        if (stack.is(Items.BOWL)) {
            if (!level.isClientSide) {
                ItemStack bowl = new ItemStack(CrucibleAdditions.VICTUS_SOUP.get());
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, bowl));
                circuit.red().setSoup(circuit.red().soup() - 1);
                level.playSound(null, circuit.pos(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
            return true;
        }
        if (stack.is(Items.BUCKET) || FluidUtil.getFluidContained(stack).map(fluid -> !fluid.isEmpty()).orElse(false)) {
            player.displayClientMessage(Component.translatable("message.crucibleadditions.soup_inside"), true);
            return true;
        }
        return false;
    }

    private static void invoke(Circuit circuit, Invocation invocation, Player player, InteractionHand hand, ItemStack wand) {
        boolean ready = switch (invocation) {
            case VACUOS -> !circuit.crucible().getAspects().isEmpty() || circuit.red().soup() > 0;
            case VICTUS -> !circuit.crucible().getTank().isEmpty();
        };
        if (!ready) {
            player.displayClientMessage(Component.translatable("message.crucibleadditions." + invocation.id + ".nothing"), true);
            return;
        }
        if (!player.getAbilities().instabuild) {
            for (Primal primal : invocation.pair) {
                if (WandAccess.getVis(wand, primal.key()) < WAND_COST) {
                    player.displayClientMessage(Component.translatable("message.crucibleadditions.wand_vis", WAND_COST / 100,
                            primal.title()), true);
                    return;
                }
            }
            ItemStack paid = wand;
            for (Primal primal : invocation.pair) {
                paid = WandAccess.withVis(paid, primal.key(), WandAccess.getVis(paid, primal.key()) - WAND_COST);
            }
            if (paid != wand) {
                player.setItemInHand(hand, paid);
            }
        }
        circuit.red().shatter();
        circuit.blue().shatter();
        switch (invocation) {
            case VACUOS -> vacuos(circuit);
            case VICTUS -> victus(circuit);
        }
        player.displayClientMessage(Component.translatable("message.crucibleadditions." + invocation.id + ".done"), true);
    }

    /** Vacuos: the crucible's aspects (and any soup) are gone, with no flux in the aura and none on the ground. */
    private static void vacuos(Circuit circuit) {
        ((CrucibleExt) circuit.crucible()).crucibleadditions$setAspects(AspectList.EMPTY);
        circuit.red().setSoup(0);
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 40, 0.3, 0.1, 0.3, 0.05);
            server.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 1.4F);
        }
    }

    /** Victus: the water and its aspects become soup, a bowl for every eighth of a bucket. */
    private static void victus(Circuit circuit) {
        int water = circuit.crucible().getTank().getFluidAmount();
        circuit.crucible().getTank().setFluid(FluidStack.EMPTY);
        ((CrucibleExt) circuit.crucible()).crucibleadditions$setAspects(AspectList.EMPTY);
        circuit.red().setSoup(Math.max(1, water * SERVINGS_PER_BUCKET / 1000));
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
            server.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
    }
}
