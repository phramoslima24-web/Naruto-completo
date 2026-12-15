package br.com.uchihaultimate;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(UchihaUltimate.MODID)
public final class UchihaUltimate {
    public static final String MODID = "uchiha_ultimate";

    public UchihaUltimate() {
        UuRegistry.register(FMLJavaModLoadingContext.get().getModEventBus());
        new com.edotensei.EdoTenseiAddon();
        new com.narutotoaddon.mangekyou.MangekyouAddon();
        new com.kamuiprison.KamuiPrisonMod();
        new com.uchihahyuga.evolution.UheMod();
        new dev.rinneganpaths.RinneganPaths();
        new br.com.obitomanguekyou.ObitoManguekyou();
    }
}
