// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.api.aura;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class AuraHelper {
    private AuraHelper() {
    }

    public static float getFlux(Level level, BlockPos pos) {
        throw new AssertionError();
    }

    public static float getFluxSaturation(Level level, BlockPos pos) {
        throw new AssertionError();
    }

    public static void addFlux(Level level, BlockPos pos, float amount) {
        throw new AssertionError();
    }

    public static float drainFlux(Level level, BlockPos pos, float amount, boolean simulate) {
        throw new AssertionError();
    }

    public static void polluteAura(Level level, BlockPos pos, float amount, boolean showEffect) {
        throw new AssertionError();
    }
}
