package net.crucibleadditions;

import java.util.EnumSet;
import java.util.Set;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.taint.flux.PhysicalFlux;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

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
 * Second-order effects: a wand on the crucible, its foci holding the two primals of a compound aspect (one in each, the pair
 * Thaumaturge makes that aspect from), burns both crystals at once, whatever charge is left in them, and 5 vis of each from the
 * wand.
 * <ul>
 * <li>Vacuos (Aer + Perditio): unmakes the crucible's aspects; half of their flux still reaches the aura.</li>
 * <li>Victus (Terra + Aqua): turns the water and its aspects into soup, ladled out with bowls.</li>
 * <li>Lux (Aer + Ignis): burns the liquid and gaseous flux around the crucible to light, and gives night vision near it.</li>
 * <li>Potentia (Ignis + Ordo): for a minute the crucible leaks five times as fast, and three quarters of that flux burns away.</li>
 * <li>Vitreus (Terra + Aer): crystallises the crucible's aspects back into vis crystals, five of an aspect each, up to five.</li>
 * <li>Permutatio (Perditio + Ordo): turns every aspect into a random other aspect of the same order.</li>
 * <li>Gelum (Ignis + Perditio): freezes the crucible; its aspects, instead of fouling the aura, curdle into a living flux slime.</li>
 * </ul>
 */
public final class Invocations {
    public static final ResourceLocation THAUMIC_SLIME = ResourceLocation.fromNamespaceAndPath("thaumaturge", "thaumic_slime");
    public static final TagKey<Item> WANDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("thaumaturge", "wands"));
    /** Vis the wand pays, of each of the two primals, in centivis. */
    public static final int WAND_COST = 500;
    /** Bowls of soup per bucket of water. */
    public static final int SERVINGS_PER_BUCKET = 8;
    /** Vacuos: the share of the unmade aspects that still reaches the aura as flux. */
    public static final float VACUOS_FLUX = 0.5F;
    public static final int LUX_RADIUS = 8;
    public static final int LUX_NIGHT_VISION = 20 * 180;
    public static final int POTENTIA_TICKS = 20 * 60;
    public static final int VITREUS_PER_CRYSTAL = 5;
    public static final int VITREUS_MAX = 5;

    public enum Invocation {
        VACUOS(Primal.AER, Primal.PERDITIO),
        VICTUS(Primal.TERRA, Primal.AQUA),
        LUX(Primal.AER, Primal.IGNIS),
        POTENTIA(Primal.IGNIS, Primal.ORDO),
        VITREUS(Primal.TERRA, Primal.AER),
        PERMUTATIO(Primal.PERDITIO, Primal.ORDO),
        GELUM(Primal.IGNIS, Primal.PERDITIO);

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
        if (!FocusBlock.isCrucible(level.getBlockState(pos))) {
            return;
        }
        Circuit circuit = Circuit.at(level, pos);
        if (circuit == null) {
            return;
        }
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (circuit.anode().soup() > 0 && soup(circuit, player, event.getHand(), stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }
        if (!stack.is(WANDS)) {
            return;
        }
        Invocation invocation = Invocation.of(circuit.anode().primal(), circuit.cathode().primal());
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
                circuit.anode().setSoup(circuit.anode().soup() - 1);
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
            case VACUOS -> !circuit.crucible().getAspects().isEmpty() || circuit.anode().soup() > 0;
            case VICTUS -> !circuit.crucible().getTank().isEmpty();
            case LUX -> true;
            case POTENTIA, PERMUTATIO, GELUM -> !circuit.crucible().getAspects().isEmpty();
            case VITREUS -> circuit.crucible().getAspects().entries().stream().anyMatch(e -> e.amount() >= VITREUS_PER_CRYSTAL);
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
        circuit.anode().shatter();
        circuit.cathode().shatter();
        switch (invocation) {
            case VACUOS -> vacuos(circuit);
            case VICTUS -> victus(circuit);
            case LUX -> lux(circuit);
            case POTENTIA -> potentia(circuit);
            case VITREUS -> vitreus(circuit);
            case PERMUTATIO -> permutatio(circuit);
            case GELUM -> gelum(circuit);
        }
        player.displayClientMessage(Component.translatable("message.crucibleadditions." + invocation.id + ".done"), true);
    }

    /** Vacuos: the crucible's aspects (and any soup) are gone, none of it on the ground and only half of it in the aura. */
    private static void vacuos(Circuit circuit) {
        int total = circuit.crucible().getAspects().totalAmount();
        ((CrucibleExt) circuit.crucible()).crucibleadditions$setAspects(AspectList.EMPTY);
        if (total > 0) {
            AuraHelper.polluteAura(circuit.level(), circuit.pos(), total * VACUOS_FLUX, true);
        }
        circuit.anode().setSoup(0);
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
        circuit.anode().setSoup(Math.max(1, water * SERVINGS_PER_BUCKET / 1000));
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
            server.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
    }

    /** Lux: liquid and gaseous flux around the crucible burns away to light; everyone near can see in the dark for a while. */
    private static void lux(Circuit circuit) {
        ServerLevel level = (ServerLevel) circuit.level();
        BlockPos center = circuit.pos();
        int burned = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-LUX_RADIUS, -4, -LUX_RADIUS), center.offset(LUX_RADIUS, 6, LUX_RADIUS))) {
            if (PhysicalFlux.isPhysicalFlux(level.getBlockState(pos))) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
                burned++;
            }
        }
        for (Player near : level.getEntitiesOfClass(Player.class, new AABB(center).inflate(LUX_RADIUS * 2))) {
            near.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, LUX_NIGHT_VISION, 0, false, true));
        }
        level.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 1.2, center.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.05);
        level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.6F);
        if (burned > 0) {
            level.playSound(null, center, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
    }

    /** Potentia: a minute of fierce boiling-off ({@link Effects#potentiaLeak}). */
    private static void potentia(Circuit circuit) {
        circuit.anode().setPotentiaUntil(circuit.level().getGameTime() + POTENTIA_TICKS);
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 30, 0.3, 0.2, 0.3, 0.05);
            server.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.8F, 0.8F);
        }
    }

    /** Vitreus: the most plentiful aspects come out as vis crystals, five of an aspect for each, at most five crystals. */
    private static void vitreus(Circuit circuit) {
        BlockEntityCrucible crucible = circuit.crucible();
        AspectList aspects = crucible.getAspects();
        DataComponentType<?> raw = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "crystal_aspect"));
        Item crystal = BuiltInRegistries.ITEM.get(Primal.CRYSTAL);
        if (raw == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        DataComponentType<AspectInstance> type = (DataComponentType<AspectInstance>) raw;
        int made = 0;
        while (made < VITREUS_MAX) {
            AspectInstance most = null;
            for (AspectInstance entry : aspects.entries()) {
                if (entry.amount() >= VITREUS_PER_CRYSTAL && (most == null || entry.amount() > most.amount())) {
                    most = entry;
                }
            }
            if (most == null) {
                break;
            }
            aspects = aspects.reduce(most.aspect(), VITREUS_PER_CRYSTAL);
            ItemStack stack = new ItemStack(crystal);
            stack.set(type, new AspectInstance(most.aspect(), 1));
            crucible.ejectItem(stack);
            made++;
        }
        ((CrucibleExt) crucible).crucibleadditions$setAspects(aspects);
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.3, 0.2, 0.3, 0.05);
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /** Permutatio: each aspect becomes a random other aspect of the same order (primal for primal, and so on). */
    private static void permutatio(Circuit circuit) {
        Level level = circuit.level();
        Registry<IAspect> registry = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        Map<Integer, List<Holder<IAspect>>> byOrder = new HashMap<>();
        Map<Holder<IAspect>, Integer> orders = new HashMap<>();
        registry.holders().forEach(holder -> byOrder.computeIfAbsent(order(holder, orders), k -> new ArrayList<>()).add(holder));
        AspectList result = AspectList.EMPTY;
        for (AspectInstance entry : circuit.crucible().getAspects().entries()) {
            List<Holder<IAspect>> same = new ArrayList<>(byOrder.getOrDefault(order(entry.aspect(), orders), List.of()));
            if (same.size() > 1) {
                same.removeIf(holder -> holder.is(entry.aspect().unwrapKey().orElseThrow()));
            }
            Holder<IAspect> next = same.isEmpty() ? entry.aspect() : same.get(level.random.nextInt(same.size()));
            result = result.add(next, entry.amount());
        }
        ((CrucibleExt) circuit.crucible()).crucibleadditions$setAspects(result);
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.3, 0.3, 0.3, 0.3);
            server.playSound(null, pos, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /** An aspect's order: 0 for a primal, otherwise one more than its deeper component. */
    private static int order(Holder<IAspect> aspect, Map<Holder<IAspect>, Integer> known) {
        Integer cached = known.get(aspect);
        if (cached != null) {
            return cached;
        }
        int order = 0;
        for (Holder<IAspect> component : aspect.value().components()) {
            order = Math.max(order, order(component, known) + 1);
        }
        known.put(aspect, order);
        return order;
    }

    /** Gelum: the water freezes and the aspects, instead of fouling the aura, curdle into a flux slime, bigger the more there was. */
    private static void gelum(Circuit circuit) {
        ServerLevel level = (ServerLevel) circuit.level();
        BlockPos pos = circuit.pos();
        int total = circuit.crucible().getAspects().totalAmount();
        ((CrucibleExt) circuit.crucible()).crucibleadditions$setAspects(AspectList.EMPTY);
        circuit.crucible().getTank().setFluid(FluidStack.EMPTY);
        circuit.syncCrucible();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // No monster lives in a peaceful world: with nothing to curdle into, the flux goes to the aura after all.
            if (total > 0) {
                AuraHelper.polluteAura(level, pos, total, true);
            }
        } else if (BuiltInRegistries.ENTITY_TYPE.get(THAUMIC_SLIME).create(level) instanceof Slime slime) {
            slime.setSize(total >= 40 ? 4 : total >= 12 ? 2 : 1, true);
            slime.moveTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(slime);
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 40, 0.3, 0.2, 0.3, 0.02);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 20, 0.3, 0.1, 0.3, 0.1);
        level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.8F, 0.6F);
        level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 1.0F, 0.6F);
    }
}
