package net.crucibleadditions.client;

import net.crucibleadditions.CrucibleAdditions;
import net.crucibleadditions.FocusBlock;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * A focus's status where the action bar goes, in two lines: what the socket holds, and below it, smaller in grey, how to get
 * the crystal out. The action bar itself has room for one line only.
 */
public final class FocusStatusHud {
    private static final int SHOW_TICKS = 60;
    private static final int FADE_TICKS = 15;

    private static Component line = Component.empty();
    private static Component hint = Component.empty();
    private static long shownAt = Long.MIN_VALUE;

    private FocusStatusHud() {
    }

    static void register(IEventBus modBus) {
        FocusBlock.status = FocusStatusHud::show;
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE,
                CrucibleAdditions.id("focus_status"), FocusStatusHud::render));
    }

    private static void show(Component line, Component hint) {
        Minecraft mc = Minecraft.getInstance();
        FocusStatusHud.line = line;
        FocusStatusHud.hint = hint;
        shownAt = mc.level == null ? 0 : mc.level.getGameTime();
        // The vanilla action bar would sit right on top of these lines.
        mc.gui.setOverlayMessage(Component.empty(), false);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) {
            return;
        }
        float age = mc.level.getGameTime() - shownAt + delta.getGameTimeDeltaPartialTick(false);
        if (age < 0 || age > SHOW_TICKS) {
            return;
        }
        float alpha = Mth.clamp((SHOW_TICKS - age) / FADE_TICKS, 0.0F, 1.0F);
        int a = Math.max(8, (int) (alpha * 255)) << 24;
        Font font = mc.font;
        int width = graphics.guiWidth();
        int y = graphics.guiHeight() - 72;
        graphics.drawString(font, line, (width - font.width(line)) / 2, y, a | 0xFFFFFF, true);
        graphics.drawString(font, hint, (width - font.width(hint)) / 2, y + 11, a | 0xA8A8A8, true);
    }
}
