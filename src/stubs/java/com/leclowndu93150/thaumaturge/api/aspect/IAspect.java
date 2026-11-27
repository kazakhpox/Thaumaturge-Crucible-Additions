// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.api.aspect;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

public interface IAspect {
    ResourceKey<Registry<IAspect>> REGISTRY_KEY = null;

    int color();

    java.util.List<net.minecraft.core.Holder<IAspect>> components();

    boolean isPrimal();
}
