package com.narutotoaddon.clanexpansion;

import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Eventos do barramento do mod (registro de atributos e capability). */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModBusEvents {
    private ModBusEvents() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.CLAN_NPC.get(), ClanNpcEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void capabilities(RegisterCapabilitiesEvent event) {
        event.register(ClanPlayerData.class);
    }
}
