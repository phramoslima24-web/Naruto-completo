package com.narutotoaddon.clanexpansion.client;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Renderiza NPCs de cla com modelo humanoide e skins proprias (assets/.../textures/entity). */
public class ClanNpcRenderer extends HumanoidMobRenderer<ClanNpcEntity, HumanoidModel<ClanNpcEntity>> {
    public ClanNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ClanNpcEntity npc) {
        return new ResourceLocation(ClanExpansionMod.MODID,
                "textures/entity/clan_" + npc.getClan().id + "_" + Math.max(0, Math.min(4, npc.getSkin())) + ".png");
    }
}
