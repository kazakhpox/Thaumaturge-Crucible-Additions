// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.api.aspect;

import java.util.List;
import net.minecraft.core.Holder;

public final class AspectList {
    public static final AspectList EMPTY = null;

    private AspectList() {
    }

    public List<AspectInstance> entries() {
        throw new AssertionError();
    }

    public boolean isEmpty() {
        throw new AssertionError();
    }

    public int totalAmount() {
        throw new AssertionError();
    }

    public int amountOf(Holder<IAspect> aspect) {
        throw new AssertionError();
    }

    public AspectList add(Holder<IAspect> aspect, int amount) {
        throw new AssertionError();
    }

    public AspectList reduce(Holder<IAspect> aspect, int amount) {
        throw new AssertionError();
    }
}
