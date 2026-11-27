package net.crucibleadditions.mixin;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.crucibleadditions.CrucibleExt;
import net.crucibleadditions.Effects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Thaumaturge's crucible, named by string (its jar is not on the compile classpath): Ignis stands in for the heat source,
 * Aer keeps liquid flux off the ground and Ordo halves the flux let into the aura ({@link Effects}).
 */
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible", remap = false)
public abstract class CrucibleMixin implements CrucibleExt {
    @Shadow
    private AspectList aspects;

    @Override
    public void crucibleadditions$setAspects(AspectList aspects) {
        this.aspects = aspects;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean crucibleadditions$ignis(BlockState state, TagKey<Block> heatSources, Operation<Boolean> original) {
        return original.call(state, heatSources) || Effects.ignis((BlockEntity) (Object) this);
    }

    @WrapOperation(method = {"spillRemnants", "spillRandom", "spillOverflow"}, at = @At(value = "INVOKE",
            target = "Lcom/leclowndu93150/thaumaturge/content/taint/flux/PhysicalFlux;spill(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"))
    private boolean crucibleadditions$aer(ServerLevel level, BlockPos pos, RandomSource random, Operation<Boolean> original) {
        return !Effects.aer((BlockEntity) (Object) this) && original.call(level, pos, random);
    }

    @ModifyArg(method = {"spillRemnants", "spillRandom", "spillOverflow"}, at = @At(value = "INVOKE",
            target = "Lcom/leclowndu93150/thaumaturge/api/aura/AuraHelper;polluteAura(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;FZ)V"),
            index = 2)
    private float crucibleadditions$ordo(float flux) {
        return Effects.ordo((BlockEntity) (Object) this, flux);
    }
}
