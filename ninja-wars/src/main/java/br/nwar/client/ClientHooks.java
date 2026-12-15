package br.nwar.client;

import br.nwar.mc.Net;
import net.minecraft.client.Minecraft;

public final class ClientHooks {
    public static void open(Net.Snapshot snapshot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DiplomacyScreen screen) {
            screen.update(snapshot); // mantém aba e rolagem
            return;
        }
        // atualização automática que chegou depois de o jogador fechar a tela: não reabrir
        if (snapshot.open()) mc.setScreen(new DiplomacyScreen(snapshot));
    }

    private ClientHooks() {}
}
