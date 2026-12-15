package com.narutotoaddon.clanexpansion;

import com.mojang.logging.LogUtils;
import com.narutotoaddon.clanexpansion.network.ModNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(ClanExpansionMod.MODID)
public class ClanExpansionMod {
    public static final String MODID = "narutoto_clanexpansion";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ClanExpansionMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(bus);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
