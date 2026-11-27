package net.crucibleadditions.client;

import net.crucibleadditions.CrucibleAdditions;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@Mod(value = CrucibleAdditions.MOD_ID, dist = Dist.CLIENT)
public final class CrucibleAdditionsClient {
    public CrucibleAdditionsClient(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
                event -> event.registerBlockEntityRenderer(CrucibleAdditions.FOCUS.get(), FocusRenderer::new));
        FocusStatusHud.register(modBus);
    }
}
