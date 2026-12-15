package br.nwar;

import br.nwar.mc.ModConfigs;
import br.nwar.mc.Net;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(NinjaWarsMod.ID)
public class NinjaWarsMod {
    public static final String ID = "nwar";

    public NinjaWarsMod() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ModConfigs.SPEC);
        Net.register();
    }
}
