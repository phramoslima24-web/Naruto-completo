package com.uchihahyuga.evolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uchihahyuga.evolution.ClientState;
import com.uchihahyuga.evolution.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Desenha um olho Rinnegan e um olho Mangekyou. As texturas do NarutoTo sao quadros de rosto inteiro (1500x1500) com
 * um olho em x 673-728 e outro em x 771-826; a metade u 0..0.5 contem so um olho e 0.5..1 so o outro.
 * Cada metade e desenhada com a textura de um dojutsu diferente. A geometria e o posicionamento copiam as camadas
 * originais do NarutoTo.
 */
public class CombinedEyesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation RINNEGAN = tex("rinnegan2");
    private static final ResourceLocation MANGEKYOU_SASUKE = tex("mangekyou_sasuke");
    private static final ResourceLocation MANGEKYOU_OBITO = tex("mangekyou_obito");
    private static final ResourceLocation MANGEKYOU_DEFAULT = tex("two_sharingan");

    private static ResourceLocation tex(String name) {
        return new ResourceLocation("narutoto", "textures/entities/" + name + ".png");
    }

    public CombinedEyesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (ClientState.phase(player.getUUID()) != 2) return;
        Minecraft mc = Minecraft.getInstance();
        if (player.isInvisible() || (mc.player != null && player.isInvisibleTo(mc.player))) return;

        double pos = Compat.getDouble(player, "sharingan_position", 1);
        float yOffset = pos == 0 ? -0.3F : (pos == 1 ? -0.25F : -0.2F);

        String owner = Compat.getString(player, "mangekyo_owner", "");
        ResourceLocation mangekyou = "sasuke".equals(owner) ? MANGEKYOU_SASUKE
                : ("obito".equals(owner) ? MANGEKYOU_OBITO : MANGEKYOU_DEFAULT);

        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        poseStack.translate(0.0F, 0.0F, -0.27F);
        poseStack.translate(0.0F, yOffset, 0.0F);
        PoseStack.Pose last = poseStack.last();
        Matrix4f pose = last.pose();
        Matrix3f normal = last.normal();
        float half = 2.1F;

        // metade u 0..0.5 -> Mangekyou ; metade u 0.5..1 -> Rinnegan
        quad(buffer.getBuffer(RenderType.entityCutoutNoCull(mangekyou)), pose, normal, -half, 0.0F, 0.0F, 0.5F, half, light);
        quad(buffer.getBuffer(RenderType.entityCutoutNoCull(RINNEGAN)), pose, normal, 0.0F, half, 0.5F, 1.0F, half, light);
        poseStack.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f pose, Matrix3f normal,
                             float x0, float x1, float u0, float u1, float half, int light) {
        vertex(vc, pose, normal, x0, half, u0, 1.0F, light);
        vertex(vc, pose, normal, x1, half, u1, 1.0F, light);
        vertex(vc, pose, normal, x1, -half, u1, 0.0F, light);
        vertex(vc, pose, normal, x0, -half, u0, 0.0F, light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, Matrix3f normal, float x, float y, float u, float v, int light) {
        vc.vertex(pose, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, 0.0F, 0.0F, -1.0F).endVertex();
    }
}
