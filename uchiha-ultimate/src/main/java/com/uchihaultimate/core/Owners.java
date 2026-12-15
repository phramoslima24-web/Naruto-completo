package com.uchihaultimate.core;

import java.util.List;

/**
 * Identificadores dos cinco Mangekyous suportados. Mantidos como String (e nao como enum do addon Mangekyou)
 * para que o nucleo (core/api) nao dependa do pacote de habilidades: evita dependencia circular.
 */
public final class Owners {
    private Owners() {}

    public static final String MADARA = "madara";
    public static final String ITACHI = "itachi";
    public static final String SHISUI = "shisui";
    public static final String SASUKE = "sasuke";
    public static final String OBITO = "obito";
    /** Dono informativo do Rinnegan extraido do Pain (nao e dono de Mangekyou). */
    public static final String PAIN = "pain";

    /**
     * Ordem FIXA do sorteio do primeiro despertar. Cada um tem exatamente 1/5 (20%) de chance: o indice e sorteado
     * com {@code nextInt(5)}, que e uniforme.
     */
    public static final List<String> LOTTERY = List.of(MADARA, ITACHI, SHISUI, SASUKE, OBITO);

    /** Quem possui Mangekyou no sistema. */
    public static boolean isMangekyouOwner(String id) {
        return id != null && LOTTERY.contains(id);
    }

    /** Dono que possui Izanagi/Izanami (e portanto pode cegar um olho). */
    public static boolean canBlind(String id) {
        return MADARA.equals(id) || ITACHI.equals(id) || SHISUI.equals(id);
    }

    // ---- chaves do historico permanente de aquisicao ----
    public static final String H_SHARINGAN = "sharingan";
    public static final String H_BYAKUGAN = "byakugan";
    public static final String H_RINNEGAN = "rinnegan";

    public static String historyMangekyou(String owner) {
        return "mangekyou:" + owner;
    }
}
