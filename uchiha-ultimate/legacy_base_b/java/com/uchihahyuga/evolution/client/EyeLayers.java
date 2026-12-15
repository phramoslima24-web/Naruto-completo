package com.uchihahyuga.evolution.client;

import com.uchihahyuga.evolution.UheMod;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

/**
 * Envolve as camadas de olho ja registradas (NarutoTo + addons) em SuppressLayer, que deixa de desenhar quando o jogador
 * esta no Byakugan/Modo Combinado, e adiciona a camada propria do Modo Combinado. Nenhuma classe de outro mod e
 * referenciada: identificamos as camadas pelo nome da classe.
 */
public final class EyeLayers {
    private static final String NT = "net.mcreator.narutoto.client.";
    private static final String BYAKUGAN_LAYER = NT + "ByakuganRenderProcedure";

    private static final Set<String> SUPPRESSED = Set.of(
            NT + "SharinganRenderProcedure",
            NT + "MangekyoRenderProcedure",
            NT + "EternalRenderProcedure",
            NT + "RinneganRenderProcedure",
            NT + "EyeMaskRenderProcedure",
            BYAKUGAN_LAYER,
            "com.rinnesharingan.client.RinneEyesLayer",
            "com.narutotoaddon.mangekyou.EyeLayer");

    private EyeLayers() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void install(PlayerRenderer pr) {
        try {
            List<RenderLayer<?, ?>> layers = layersOf(pr);
            if (layers != null) {
                int wrapped = 0;
                for (int i = 0; i < layers.size(); i++) {
                    RenderLayer<?, ?> l = layers.get(i);
                    String n = l.getClass().getName();
                    if (SUPPRESSED.contains(n)) {
                        layers.set(i, new SuppressLayer(pr, (RenderLayer) l, n.equals(BYAKUGAN_LAYER)));
                        wrapped++;
                    }
                }
                UheMod.LOGGER.info("Camadas de olho envolvidas: {}", wrapped);
            }
        } catch (Throwable t) {
            UheMod.LOGGER.error("Falha ao envolver camadas de olho", t);
        }
        pr.addLayer(new CombinedEyesLayer(pr));
    }

    /** Localiza LivingEntityRenderer#layers pelo tipo (List), independente do mapeamento de nomes. */
    @SuppressWarnings("unchecked")
    private static List<RenderLayer<?, ?>> layersOf(PlayerRenderer pr) throws IllegalAccessException {
        for (Field f : LivingEntityRenderer.class.getDeclaredFields()) {
            if (List.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                return (List<RenderLayer<?, ?>>) f.get(pr);
            }
        }
        UheMod.LOGGER.error("Lista de camadas nao encontrada em LivingEntityRenderer");
        return null;
    }
}
