package br.com.obitomanguekyou;

import net.mcreator.narutoto.network.NarutotoModVariables.PlayerVariables;

/**
 * Regras do Kamui usadas pelos mixins. O Narutoto original so deixa usar o Kamui na forma 2 do Sharingan
 * (Mangekyou) e, no clique do Kamui, exige o dono "obito". Aqui qualquer Mangekyou ativo (forma 2, Eterno ou
 * Rinnegan) conta como o Mangekyou do Obito, seja qual for o dono gravado (sasuke, obito ou vazio).
 */
public final class ObitoRules {
    private ObitoRules() {}

    /** Forma do Sharingan vista pelo Kamui: 2 para qualquer forma Mangekyou ou maior; as demais ficam como estao. */
    public static double kamuiForm(PlayerVariables vars) {
        double form = vars.if_sharigan;
        return form >= 2.0D ? 2.0D : form;
    }

    /** Dono do Mangekyou visto pelo Kamui: "obito" sempre que o Mangekyou esta ativo. */
    public static String kamuiOwner(PlayerVariables vars) {
        return vars.if_sharigan >= 2.0D ? "obito" : vars.mangekyo_owner;
    }
}
