package br.com.uchihaultimate.client;

import br.com.uchihaultimate.entity.ObitoNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class ObitoNpcRenderer extends GeoEntityRenderer<ObitoNpcEntity> {
    public ObitoNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ObitoNpcModel());
        this.shadowRadius = 0.5F;
    }

    @Override
    public RenderType getRenderType(ObitoNpcEntity animatable, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(getTextureLocation(animatable));
    }
}
