package com.uchihahyuga.evolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.uchihahyuga.evolution.ClientState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Fase 1 (Byakugan): so a camada original do Byakugan desenha. Fase 2 (Combinado): nenhuma camada original desenha. */
public class SuppressLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> delegate;
    private final boolean byakuganLayer;

    public SuppressLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                         RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> delegate,
                         boolean byakuganLayer) {
        super(parent);
        this.delegate = delegate;
        this.byakuganLayer = byakuganLayer;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        int phase = ClientState.phase(player.getUUID());
        if (phase >= 2) return;
        if (phase == 1 && !byakuganLayer) return;
        delegate.render(poseStack, buffer, light, player, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
    }
}
