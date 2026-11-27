package net.crucibleadditions.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.crucibleadditions.CrucibleAdditions;
import net.crucibleadditions.FocusBlock;
import net.crucibleadditions.FocusBlockEntity;
import net.crucibleadditions.Primal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/**
 * The crystal turning slowly in its socket, the charge bar beside it, and, for the anode focus, the Victus soup in the crucible.
 * Drawn in the focus's own frame with the crucible to the north (-Z), as the block model is.
 */
public final class FocusRenderer implements BlockEntityRenderer<FocusBlockEntity> {
    private static final ResourceLocation WHITE = CrucibleAdditions.id("textures/misc/white.png");
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final int SOUP_COLOR = 0xC4512E;
    private static final float PX = 1.0F / 16.0F;

    public FocusRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(FocusBlockEntity pole, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = pole.getBlockState().getValue(FocusBlock.FACING);
        if (pole.isAnode() && pole.soup() > 0) {
            soup(pole, facing, pose, buffers);
        }
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        Primal primal = pole.primal();
        if (primal != null) {
            float time = (pole.getLevel() == null ? 0 : pole.getLevel().getGameTime()) + partialTick;
            pose.pushPose();
            pose.translate(0.0, 0.0, -0.5 + 3.5 * PX);
            pose.mulPose(Axis.ZP.rotationDegrees(time * 2.0F));
            pose.scale(0.42F, 0.42F, 0.42F);
            Minecraft.getInstance().getItemRenderer().renderStatic(pole.crystal(), ItemDisplayContext.FIXED,
                    pole.locked() ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, pose, buffers, pole.getLevel(), 0);
            pose.popPose();
        }
        chargeBar(pole, primal, pose, buffers, light);
        pose.popPose();
    }

    private static void chargeBar(FocusBlockEntity pole, Primal primal, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        float x0 = 11.4F * PX - 0.5F;
        float x1 = 12.6F * PX - 0.5F;
        float y0 = 4.0F * PX - 0.5F;
        float y1 = 12.0F * PX - 0.5F;
        float z = -0.5F + 2.05F * PX;
        quad(vc, pose, x0, y0, x1, y1, z, 0x1A1414, light);
        if (primal != null) {
            float level = pole.charge() / (float) FocusBlockEntity.MAX_CHARGE;
            int color = primal == Primal.PERDITIO ? 0x6A6A6A : primal.color;
            quad(vc, pose, x0 + 0.2F * PX, y0 + 0.2F * PX, x1 - 0.2F * PX, y0 + 0.2F * PX + (y1 - y0 - 0.4F * PX) * level, z + 0.02F * PX,
                    color, LightTexture.FULL_BRIGHT);
        }
    }

    private static void quad(VertexConsumer vc, PoseStack pose, float x0, float y0, float x1, float y1, float z, int rgb, int light) {
        var last = pose.last();
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        vc.addVertex(last, x0, y0, z).setColor(r, g, b, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 0, 1);
        vc.addVertex(last, x1, y0, z).setColor(r, g, b, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 0, 1);
        vc.addVertex(last, x1, y1, z).setColor(r, g, b, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 0, 1);
        vc.addVertex(last, x0, y1, z).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 0, 1);
    }

    /** The soup's surface in the crucible next door, lower with every bowl taken. */
    private static void soup(FocusBlockEntity pole, Direction facing, PoseStack pose, MultiBufferSource buffers) {
        BlockPos crucible = pole.getBlockPos().relative(facing);
        int light = pole.getLevel() == null ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(pole.getLevel(), crucible);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
        VertexConsumer vc = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        float full = Math.min(1.0F, pole.soup() / 8.0F);
        float y = 0.3F + 0.55F * full;
        float lo = 2.0F * PX;
        float hi = 1.0F - 2.0F * PX;
        int r = SOUP_COLOR >> 16 & 255;
        int g = SOUP_COLOR >> 8 & 255;
        int b = SOUP_COLOR & 255;
        pose.pushPose();
        pose.translate(facing.getStepX(), 0.0, facing.getStepZ());
        var last = pose.last();
        float u0 = sprite.getU(0.125F);
        float u1 = sprite.getU(0.875F);
        float v0 = sprite.getV(0.125F);
        float v1 = sprite.getV(0.875F);
        vc.addVertex(last, lo, y, lo).setColor(r, g, b, 235).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, lo, y, hi).setColor(r, g, b, 235).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, hi, y, hi).setColor(r, g, b, 235).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        vc.addVertex(last, hi, y, lo).setColor(r, g, b, 235).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, 0, 1, 0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(FocusBlockEntity pole) {
        return new AABB(pole.getBlockPos()).inflate(1.0);
    }
}
