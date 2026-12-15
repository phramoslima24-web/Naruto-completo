package com.uchihaultimate.mangekyou;

import net.minecraftforge.common.ForgeConfigSpec;

/** Config comum (config/uchiha_ultimate-common.toml). */
public final class MangekyouConfig {
    private MangekyouConfig() {}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue AUTO_PLACE_BAR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Barra de jutsus do Narutoto").push("bar");
        AUTO_PLACE_BAR = b.comment(
                "true = os jutsus novos dos olhos entram sozinhos no primeiro slot livre da barra.",
                "false (padrao) = voce escolhe o slot no menu de dojutsu (botoes de slot + \"Aprender\").")
                .define("autoPlaceBar", false);
        b.pop();
        SPEC = b.build();
    }
}
