package com.narutotoaddon.clanexpansion.client;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Limpa o estado local ao sair do mundo/servidor (evita mostrar dados de cla do mundo anterior). */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientClanData.apply(new CompoundTag());
    }
}
