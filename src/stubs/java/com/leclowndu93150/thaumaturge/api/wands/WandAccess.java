// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.api.wands;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

public final class WandAccess {
    private WandAccess() {
    }

    /** Centivis: 100 is one vis. */
    public static int getVis(ItemStack wand, ResourceKey<IAspect> aspect) {
        throw new AssertionError();
    }

    public static ItemStack withVis(ItemStack wand, ResourceKey<IAspect> aspect, int centivis) {
        throw new AssertionError();
    }
}
