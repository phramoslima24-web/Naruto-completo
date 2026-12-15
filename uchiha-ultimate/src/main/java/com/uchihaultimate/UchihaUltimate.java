package com.uchihaultimate;

import com.uchihaultimate.mangekyou.MangekyouModule;
import com.uchihaultimate.network.UUNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Uchiha Ultimate: sistema central de olhos + Mangekyou, para o Narutoto 0.4.1 (Forge 1.20.1). */
@Mod(UchihaUltimate.MODID)
public class UchihaUltimate {
    public static final String MODID = "uchiha_ultimate";

    public UchihaUltimate() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.ITEMS.register(bus);
        ModRegistry.ENTITIES.register(bus);
        ModRegistry.TABS.register(bus);
        MangekyouModule.init(bus); // registros e eventos do Mangekyou (habilidades, Susanoo, Izanagi...)
        bus.addListener(this::commonSetup);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.uchihaultimate.client.UchihaClient::init);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(UUNetwork::register);
    }
}
