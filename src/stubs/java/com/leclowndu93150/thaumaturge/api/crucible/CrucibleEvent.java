// Compile-only stub: the signature of a Thaumaturge class this mod calls, with no code. Never shipped; the real class is there at run time.
package com.leclowndu93150.thaumaturge.api.crucible;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockEvent;

public abstract class CrucibleEvent extends BlockEvent {
    private CrucibleEvent() {
        super(null, null, null);
    }

    public Player getPlayer() {
        throw new AssertionError();
    }

    public static final class Crafted extends CrucibleEvent {
        private Crafted() {
        }

        public ItemStack getResult() {
            throw new AssertionError();
        }
    }
}
