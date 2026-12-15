package br.narutoui;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Parte 9: somente cliente. Nao registra nada no servidor nem altera o gameplay das outras partes. */
@Mod(NarutoUi.ID)
public class NarutoUi {
    public static final String ID = "narutoto_ui";

    public NarutoUi() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Cfg.SPEC);
        Client.init(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
