package com.uchihahyuga.evolution.client;

import com.uchihahyuga.evolution.UheMod;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** LOWEST: roda depois dos AddLayers do NarutoTo e dos addons, entao todas as camadas de olho ja existem. */
@Mod.EventBusSubscriber(modid = UheMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModEvents {
    private ClientModEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAddLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : new String[]{"default", "slim"}) {
            EntityRenderer<? extends Player> r = e.getSkin(skin);
            if (r instanceof PlayerRenderer pr) {
                EyeLayers.install(pr);
            }
        }
    }
}
