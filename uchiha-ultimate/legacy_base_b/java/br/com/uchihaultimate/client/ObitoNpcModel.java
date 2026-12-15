package br.com.uchihaultimate.client;

import br.com.uchihaultimate.UchihaUltimate;
import br.com.uchihaultimate.entity.ObitoNpcEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** Reaproveita o modelo e as animacoes "npc" do Narutoto (os mesmos do Pain); so a textura e do Obito. */
public class ObitoNpcModel extends GeoModel<ObitoNpcEntity> {
    @Override
    public ResourceLocation getModelResource(ObitoNpcEntity e) {
        return new ResourceLocation("narutoto", "geo/npc.geo.json");
    }

    @Override
    public ResourceLocation getAnimationResource(ObitoNpcEntity e) {
        return new ResourceLocation("narutoto", "animations/npc.animation.json");
    }

    @Override
    public ResourceLocation getTextureResource(ObitoNpcEntity e) {
        return new ResourceLocation(UchihaUltimate.MODID, "textures/entity/" + (e.isRenegade() ? "obito_renegade" : "obito") + ".png");
    }

    @Override
    public void setCustomAnimations(ObitoNpcEntity animatable, long instanceId, AnimationState<ObitoNpcEntity> state) {
        CoreGeoBone head = this.getAnimationProcessor().getBone("head");
        if (head != null) {
            EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            head.setRotX(data.headPitch() * ((float) Math.PI / 180F));
            head.setRotY(data.netHeadYaw() * ((float) Math.PI / 180F));
        }
    }
}
