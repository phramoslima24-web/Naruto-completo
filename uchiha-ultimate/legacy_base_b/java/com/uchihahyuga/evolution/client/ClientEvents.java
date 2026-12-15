package com.uchihahyuga.evolution.client;

import com.uchihahyuga.evolution.ClientState;
import com.uchihahyuga.evolution.Compat;
import com.uchihahyuga.evolution.Net;
import com.uchihahyuga.evolution.RinneCompat;
import com.uchihahyuga.evolution.UheMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/**
 * Nao registra KeyMapping novo. Reaproveita o KeyMapping original do NarutoTo (key.narutoto.upgrade_sharingan),
 * do mesmo modo que o addon Rinne-Sharingan, e so envia o pacote quando o Rinne-Sharingan ja esta ativo
 * (cenario em que o addon Rinne nao envia nada), evitando ativacao dupla.
 */
@Mod.EventBusSubscriber(modid = UheMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEvents {
    private static final String UPGRADE_KEY = "key.narutoto.upgrade_sharingan";

    private ClientEvents() {}

    @SubscribeEvent
    public static void onKey(InputEvent.Key e) {
        if (e.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        KeyMapping upgrade = null;
        for (KeyMapping km : mc.options.keyMappings) {
            if (UPGRADE_KEY.equals(km.getName())) {
                upgrade = km;
                break;
            }
        }
        if (upgrade == null || !upgrade.matches(e.getKey(), e.getScanCode())) return;

        UUID id = mc.player.getUUID();
        if (ClientState.phase(id) >= 2) return; // ja no Modo Combinado: nada muda

        double stage = Compat.getDouble(mc.player, "if_sharigan", 0);
        boolean pre = RinneCompat.present()
                ? (RinneCompat.clientActive(id) && (stage == 3 || stage == 4))
                : stage == 4;
        if (pre) Net.CH.sendToServer(new Net.AdvancePacket());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientState.clear();
    }
}
