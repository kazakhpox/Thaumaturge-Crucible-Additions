package net.crucibleadditions;

import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A crucible with its two poles: red on one side wall, blue on the opposite one. Without both, the crystals do nothing.
 */
public record Circuit(BlockEntityCrucible crucible, PoleBlockEntity red, PoleBlockEntity blue) {
    /** How close a player has to be for the crystals to work on their own. */
    public static final double PLAYER_RANGE = 24.0;

    @Nullable
    public static Circuit at(Level level, BlockPos cruciblePos) {
        if (!(level.getBlockEntity(cruciblePos) instanceof BlockEntityCrucible crucible)) {
            return null;
        }
        PoleBlockEntity red = null;
        PoleBlockEntity blue = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = cruciblePos.relative(side);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof PoleBlock pole && state.getValue(PoleBlock.FACING) == side.getOpposite()
                    && level.getBlockEntity(at) instanceof PoleBlockEntity entity) {
                if (pole.red) {
                    red = entity;
                } else {
                    blue = entity;
                }
            }
        }
        if (red == null || blue == null) {
            return null;
        }
        BlockPos r = red.getBlockPos();
        BlockPos b = blue.getBlockPos();
        if (r.getX() + b.getX() != 2 * cruciblePos.getX() || r.getZ() + b.getZ() != 2 * cruciblePos.getZ()) {
            return null;
        }
        return new Circuit(crucible, red, blue);
    }

    public Level level() {
        return crucible.getLevel();
    }

    public BlockPos pos() {
        return crucible.getBlockPos();
    }

    /** The base effects work on their own only while a player is near. */
    public boolean attended() {
        BlockPos pos = pos();
        return level().hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, PLAYER_RANGE);
    }

    /** The pole whose crystal of this primal has charge: of two, the one already spent from, so the full one stays removable. */
    @Nullable
    public PoleBlockEntity holding(Primal primal) {
        PoleBlockEntity best = null;
        for (PoleBlockEntity pole : new PoleBlockEntity[]{red, blue}) {
            if (pole.primal() == primal && pole.charge() > 0 && (best == null || pole.charge() < best.charge())) {
                best = pole;
            }
        }
        return best;
    }

    public boolean has(Primal primal) {
        return holding(primal) != null;
    }

    /** Spends charge for an effect of this primal; false (and nothing spent) without a charged crystal. */
    public boolean spend(Primal primal, int amount) {
        PoleBlockEntity pole = holding(primal);
        if (pole == null) {
            return false;
        }
        pole.drain(amount);
        return true;
    }

    /** Syncs the crucible to clients after its contents were changed from outside. */
    public void syncCrucible() {
        crucible.setChanged();
        level().sendBlockUpdated(pos(), crucible.getBlockState(), crucible.getBlockState(), 3);
    }
}
