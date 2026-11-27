package net.crucibleadditions;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.crucible.CrucibleEvent;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * What each primal crystal does for its crucible, by itself, while a player is near. Each effect spends the crystal's charge
 * ({@link FocusBlockEntity#MAX_CHARGE} for a full one):
 * <ul>
 * <li>Ignis heats the crucible with no fire under it, for free: it is no more than a fire would do.</li>
 * <li>Aqua keeps it full of water: 1 charge per 5 mB (5 buckets).</li>
 * <li>Aer blows liquid flux away instead of letting it spill on the ground: 20 charge a puddle.</li>
 * <li>Ordo holds back a quarter of the flux the crucible lets into the aura: 4 charge per flux kept back (at least 1).</li>
 * <li>Terra gives each craft a 10% chance to come out twice: 15 charge a craft.</li>
 * <li>Perditio draws flux from the aura back into the water as Vitium, and, where the aura is thick with flux, now and then
 * as a random aspect: 1 flux every 10 seconds, 20 charge each.</li>
 * </ul>
 * While Potentia ({@link Invocations}) burns in the crucible, its leaks come five times as fast and three quarters of their flux,
 * goo or aura, burns away.
 */
public final class Effects {
    public static final int AQUA_MB_PER_CHARGE = 5;
    public static final int AER_PER_SPILL = 20;
    public static final int ORDO_PER_FLUX = 4;
    public static final float ORDO_SHARE = 0.25F;
    public static final float POTENTIA_BURNS = 0.75F;
    public static final int TERRA_PER_CRAFT = 15;
    public static final float TERRA_CHANCE = 0.10F;
    public static final int PERDITIO_INTERVAL = 200;
    public static final int PERDITIO_PER_FLUX = 20;
    public static final float PERDITIO_THICK_FLUX = 0.25F;
    public static final float PERDITIO_RANDOM_CHANCE = 0.3F;

    private Effects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(CrucibleEvent.Crafted.class, Effects::terra);
    }

    private static Circuit active(BlockEntity crucible) {
        Level level = crucible.getLevel();
        if (level == null || level.isClientSide) {
            return null;
        }
        Circuit circuit = Circuit.at(level, crucible.getBlockPos());
        return circuit != null && circuit.attended() ? circuit : null;
    }

    /** Called by the crucible each tick it has water and no heat source under it: true if Ignis heats it instead. */
    public static boolean ignis(BlockEntity crucible) {
        Circuit circuit = active(crucible);
        if (circuit == null || !circuit.has(Primal.IGNIS)) {
            return false;
        }
        if (circuit.level() instanceof ServerLevel server && server.random.nextInt(40) == 0) {
            BlockPos pos = circuit.pos();
            server.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 3, 0.3, 0.02, 0.3, 0.0);
        }
        return true;
    }

    /** Called before the crucible spills a puddle of liquid flux: true if Potentia burns it or Aer blows it away. */
    public static boolean aer(BlockEntity crucible) {
        Circuit burning = potentia(crucible);
        if (burning != null && burning.level().random.nextFloat() < POTENTIA_BURNS) {
            return true;
        }
        Circuit circuit = active(crucible);
        if (circuit == null || !circuit.spend(Primal.AER, AER_PER_SPILL)) {
            return false;
        }
        if (circuit.level() instanceof ServerLevel server) {
            BlockPos pos = circuit.pos();
            server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.25, 0.1, 0.25, 0.04);
        }
        return true;
    }

    /** The flux the crucible is about to let into the aura: a quarter of it while Potentia burns, and a quarter less with Ordo. */
    public static float ordo(BlockEntity crucible, float flux) {
        if (flux <= 0.0F) {
            return flux;
        }
        if (potentia(crucible) != null) {
            flux *= 1.0F - POTENTIA_BURNS;
        }
        Circuit circuit = active(crucible);
        float kept = flux * ORDO_SHARE;
        if (circuit == null || !circuit.spend(Primal.ORDO, Math.max(1, (int) Math.ceil(kept * ORDO_PER_FLUX)))) {
            return flux;
        }
        return flux - kept;
    }

    /** The crucible's circuit while Potentia burns in it, else null. Works with no one near: the wand set it going. */
    private static Circuit potentia(BlockEntity crucible) {
        Level level = crucible.getLevel();
        if (level == null || level.isClientSide) {
            return null;
        }
        Circuit circuit = Circuit.at(level, crucible.getBlockPos());
        return circuit != null && circuit.anode().potentiaUntil() > level.getGameTime() ? circuit : null;
    }

    /** Called by the crucible each tick: how much more to advance its leak counter (4 while Potentia burns, for five times as fast). */
    public static int potentiaLeak(BlockEntity crucible) {
        Circuit circuit = potentia(crucible);
        if (circuit == null) {
            return 0;
        }
        if (circuit.level() instanceof ServerLevel server && server.random.nextInt(4) == 0) {
            BlockPos pos = circuit.pos();
            server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 2, 0.25, 0.05, 0.25, 0.01);
        }
        return 4;
    }

    private static void terra(CrucibleEvent.Crafted event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(level.getBlockEntity(event.getPos()) instanceof BlockEntityCrucible crucible)) {
            return;
        }
        Circuit circuit = active(crucible);
        if (circuit == null || !circuit.spend(Primal.TERRA, TERRA_PER_CRAFT)) {
            return;
        }
        ItemStack result = event.getResult();
        if (!result.isEmpty() && level.random.nextFloat() < TERRA_CHANCE) {
            crucible.ejectItem(result.copy());
            BlockPos pos = event.getPos();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.0);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.4F);
        }
    }

    /** The anode focus's server tick: Aqua and Perditio, which work on a timer rather than on the crucible's own events. */
    static void tick(Level level, BlockPos pos, BlockState state, FocusBlockEntity pole) {
        long time = level.getGameTime();
        if (time % 20 != 7) {
            return;
        }
        Circuit circuit = Circuit.at(level, pos.relative(state.getValue(FocusBlock.FACING)));
        if (circuit == null || !circuit.attended()) {
            return;
        }
        aqua(circuit);
        if (time % PERDITIO_INTERVAL == 7) {
            perditio(circuit);
        }
    }

    private static void aqua(Circuit circuit) {
        FluidTank tank = circuit.crucible().getTank();
        int missing = tank.getCapacity() - tank.getFluidAmount();
        if (missing <= 0 || circuit.anode().soup() > 0 || !circuit.has(Primal.AQUA)
                || !(tank.isEmpty() || tank.getFluid().is(Fluids.WATER))) {
            return;
        }
        int filled = tank.fill(new FluidStack(Fluids.WATER, missing), IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return;
        }
        circuit.spend(Primal.AQUA, Math.max(1, (filled + AQUA_MB_PER_CHARGE - 1) / AQUA_MB_PER_CHARGE));
        circuit.syncCrucible();
        BlockPos pos = circuit.pos();
        if (circuit.level() instanceof ServerLevel server) {
            Vec3 from = circuit.cathode().crystalPoint();
            server.sendParticles(ParticleTypes.SPLASH, from.x, from.y + 0.3, from.z, 8, 0.1, 0.05, 0.1, 0.0);
            server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.4F, 1.3F);
        }
    }

    private static void perditio(Circuit circuit) {
        Level level = circuit.level();
        BlockPos pos = circuit.pos();
        if (circuit.crucible().getTank().isEmpty() || circuit.anode().soup() > 0 || !circuit.has(Primal.PERDITIO)
                || AuraHelper.getFlux(level, pos) < 1.0F) {
            return;
        }
        boolean thick = AuraHelper.getFluxSaturation(level, pos) >= PERDITIO_THICK_FLUX;
        float drawn = AuraHelper.drainFlux(level, pos, 1.0F, false);
        if (drawn <= 0.0F) {
            return;
        }
        Registry<IAspect> aspects = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        Holder<IAspect> aspect = null;
        if (thick && level.random.nextFloat() < PERDITIO_RANDOM_CHANCE) {
            aspect = aspects.getRandom(level.random).orElse(null);
        }
        if (aspect == null) {
            aspect = aspects.getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", "vitium"))).orElse(null);
        }
        if (aspect == null) {
            return;
        }
        circuit.crucible().addAspects(aspect, Math.max(1, Math.round(drawn)));
        circuit.spend(Primal.PERDITIO, PERDITIO_PER_FLUX);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0.0);
        }
    }
}
