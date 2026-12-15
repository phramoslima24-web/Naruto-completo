package br.com.obitomanguekyou;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public final class ObitoManguekyou {
    public static final String MODID = "uchiha_ultimate";

    public ObitoManguekyou() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(ExtraBridge::onCreativeTab);
        MinecraftForge.EVENT_BUS.register(ObitoEvents.class);
    }
}
