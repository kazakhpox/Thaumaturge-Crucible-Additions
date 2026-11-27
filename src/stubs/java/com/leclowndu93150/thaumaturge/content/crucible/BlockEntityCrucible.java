// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.content.crucible;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class BlockEntityCrucible extends BlockEntity {
    private BlockEntityCrucible(BlockPos pos, BlockState state) {
        super(null, pos, state);
    }

    public AspectList getAspects() {
        throw new AssertionError();
    }

    public int addAspects(Holder<IAspect> aspect, int amount) {
        throw new AssertionError();
    }

    public FluidTank getTank() {
        throw new AssertionError();
    }

    public short getHeat() {
        throw new AssertionError();
    }

    public void ejectItem(ItemStack stack) {
        throw new AssertionError();
    }
}
