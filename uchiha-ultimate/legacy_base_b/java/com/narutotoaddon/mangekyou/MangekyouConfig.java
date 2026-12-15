package com.narutotoaddon.mangekyou;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Config comum (config/narutoto_mangekyou-common.toml).
 *
 * A partir da 2.9.0 os Mangekyous NAO caem mais de nenhum NPC (os drops e a config deles foram removidos): os
 * implantes e as habilidades vem dos olhos extraidos (addon "Extracao de Olhos") ou dos itens da aba criativa.
 */
public final class MangekyouConfig {
    private MangekyouConfig() {}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue AWAKEN_LOTTERY, AUTO_PLACE_BAR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Despertar do Mangekyou").push("awakening");
        AWAKEN_LOTTERY = b.comment(
                "Sorteio do primeiro despertar: quem chega ao Mangekyou (estagio 2) sem nenhum implante ganha, de graca,",
                "o implante de Sasuke, Madara, Itachi ou Shisui sorteado (uma unica vez).",
                "false (padrao) = nao sorteia; os poderes so vem de olhos extraidos/implantados.",
                "true = comportamento antigo (2.8.0 e anteriores).")
                .define("awakenLottery", false);
        b.pop();
        b.comment("Barra de jutsus do Narutoto").push("bar");
        AUTO_PLACE_BAR = b.comment(
                "true = os jutsus novos dos olhos entram sozinhos no primeiro slot livre da barra.",
                "false (padrao) = voce escolhe o slot no menu de dojutsu (botoes de slot + \"Aprender\").")
                .define("autoPlaceBar", false);
        b.pop();
        SPEC = b.build();
    }
}
