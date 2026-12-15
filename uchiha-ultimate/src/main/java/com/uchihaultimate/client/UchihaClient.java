package com.uchihaultimate.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.uchihaultimate.ModRegistry;
import com.uchihaultimate.eyes.ClientEyeCache;
import com.uchihaultimate.eyes.client.EyeClientHooks;
import com.uchihaultimate.eyes.client.EyeLayer;
import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.network.RemoveEyePacket;
import com.uchihaultimate.network.UUNetwork;
import com.uchihaultimate.entity.CorpseEntity;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;

/** Registro e eventos do cliente: tecla P (retirar olho), overlay, camada de olhos independentes e renderer do cadaver. */
public final class UchihaClient {
    private UchihaClient() {}

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public static final KeyMapping REMOVE_EYE = new KeyMapping("key.uchiha_ultimate.remove_eye", InputConstants.KEY_P,
            "key.categories.uchiha_ultimate");

    /** Camadas do Narutoto que desenham os dois olhos de uma vez: sao substituidas pela EyeLayer (por olho). */
    private static final Set<String> REPLACED = new HashSet<>();
    private static final Set<PlayerRenderer> PATCHED = Collections.newSetFromMap(new WeakHashMap<>());
    private static Field layersField;

    static {
        REPLACED.add("net.mcreator.narutoto.client.ByakuganRenderProcedure");
        REPLACED.add("net.mcreator.narutoto.client.SharinganRenderProcedure");
        REPLACED.add("net.mcreator.narutoto.client.MangekyoRenderProcedure");
        REPLACED.add("net.mcreator.narutoto.client.EternalRenderProcedure");
        REPLACED.add("net.mcreator.narutoto.client.RinneganRenderProcedure");
    }

    public static void init() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(UchihaClient::onKeys);
        modBus.addListener(UchihaClient::onOverlays);
        modBus.addListener(UchihaClient::onRenderers);
        MinecraftForge.EVENT_BUS.register(UchihaClient.class);
    }

    private static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(REMOVE_EYE);
    }

    private static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("eye_removal", (gui, graphics, partialTick, width, height) ->
                EyeClientHooks.renderOverlay(graphics, partialTick, width, height));
    }

    private static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.CORPSE.get(), CorpseRenderer::new);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        EyeClientHooks.clientTick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            while (REMOVE_EYE.consumeClick()) {
                // descarta cliques com menu aberto
            }
            return;
        }
        while (REMOVE_EYE.consumeClick()) {
            // P = olho esquerdo, SHIFT + P = olho direito
            UUNetwork.CH.sendToServer(new RemoveEyePacket(mc.player.isShiftKeyDown()));
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientEyeCache.clear();
        EyeClientHooks.reset();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        PlayerRenderer renderer = event.getRenderer();
        if (!PATCHED.add(renderer)) return;
        try {
            if (layersField == null) {
                for (Field f : LivingEntityRenderer.class.getDeclaredFields()) {
                    if (List.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        layersField = f;
                        break;
                    }
                }
            }
            if (layersField == null) return;
            List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layers =
                    (List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>>) layersField.get(renderer);
            Iterator<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> it = layers.iterator();
            while (it.hasNext()) {
                if (REPLACED.contains(it.next().getClass().getName())) it.remove();
            }
            layers.add(new EyeLayer(renderer));
        } catch (Throwable t) {
            LOGGER.error("Nao foi possivel instalar a camada de olhos independentes", t);
        }
    }

    /** Ninja morrendo: esconde o tombo de lado do mob original, porque o cadaver ja cai no mesmo lugar. */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (!entity.isDeadOrDying() || !com.uchihaultimate.event.CorpseRules.isNinjaCorpse(entity)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null) return;
        String id = key.toString();
        if (!entity.level().getEntitiesOfClass(CorpseEntity.class, entity.getBoundingBox().inflate(1.0D),
                c -> c.getEntityTypeId().equals(id)).isEmpty()) {
            event.setCanceled(true);
        }
    }
}
