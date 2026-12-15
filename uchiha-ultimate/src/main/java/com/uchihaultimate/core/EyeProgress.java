package com.uchihaultimate.core;

import java.util.ArrayList;
import java.util.List;

/**
 * PROGRESSO DE EVOLUCAO dos Dojutsus (regra pura, usada pela interface e pelos comandos). Descreve cada etapa que o
 * NarutoTo / o projeto conhece: Mangekyou, Mangekyou Eterno, Rinnegan e Rinne Sharingan. Nao existem etapas para o
 * Byakugan nem um "Sharingan de tres tomoe": nenhum dos dois existe como evolucao no NarutoTo 0.4.1 nem nas referencias.
 */
public final class EyeProgress {
    private EyeProgress() {}

    public enum Id {
        MANGEKYOU("mangekyou"),
        ETERNAL("eternal"),
        RINNEGAN("rinnegan"),
        RINNE_SHARINGAN("rinne_sharingan");

        public final String key;

        Id(String key) {
            this.key = key;
        }
    }

    /**
     * Uma etapa. {@code have}/{@code need} medem o andamento (ex.: olhos exigidos 1/2; Mangekyous coletados 3/6);
     * {@code arg} e um dono (madara/itachi...) usado no texto da dica, ou "".
     */
    public record Step(Id id, boolean done, int have, int need, String arg) {
        public String nameKey() {
            return "evolution.uchiha_ultimate." + id.key;
        }

        public String hintKey() {
            return "evolution.uchiha_ultimate." + id.key + ".hint";
        }
    }

    public static List<Step> steps(EyeData d) {
        List<Step> out = new ArrayList<>(4);
        boolean mk = d.sharinganLevel() >= 2 || (d.awakened && !d.awakenedOwner.isEmpty());
        out.add(new Step(Id.MANGEKYOU, mk, mk ? 1 : 0, 1, d.awakened ? d.awakenedOwner : ""));

        out.add(new Step(Id.ETERNAL, d.eternalUnlocked, d.eternalUnlocked ? 2 : EyeRules.eternalProgress(d), 2,
                EyeRules.eternalOwner(d)));

        boolean rinnegan = d.hasHistory(Owners.H_RINNEGAN) || d.sharinganLevel() >= 4;
        out.add(new Step(Id.RINNEGAN, rinnegan, rinnegan ? 1 : 0, 1, ""));

        int collected = 0;
        for (String owner : Owners.LOTTERY) if (d.hasHistory(Owners.historyMangekyou(owner))) collected++;
        int have = collected + (rinnegan ? 1 : 0);
        out.add(new Step(Id.RINNE_SHARINGAN, d.rinneUnlocked, d.rinneUnlocked ? Owners.LOTTERY.size() + 1 : have,
                Owners.LOTTERY.size() + 1, ""));
        return out;
    }
}
