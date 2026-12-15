package com.uchihaultimate.core;

import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeType;
import javax.annotation.Nullable;

/**
 * Regras PURAS de transplante: validar se um olho pode entrar em um lado, aplicar a troca sobre o {@link EyeData} e
 * PREVER o resultado (usado pela interface para avisar o que a troca vai causar). Nao toca em mundo, rede nem itens:
 * o servidor ({@link EyeService}) chama {@link #check} e {@link #apply}; o cliente chama {@link #preview}.
 */
public final class EyeTransplants {
    private EyeTransplants() {}

    /** Resultado da validacao. {@link #messageKey()} e a chave de traducao da recusa. */
    public enum Verdict {
        OK,
        /** O item nao representa um olho instalavel (orbita vazia / item que nao e olho). */
        NOT_AN_EYE,
        /** Dono do olho incompativel com o tipo (ex.: Sharingan com dono de Mangekyou, NBT adulterada). */
        INVALID_OWNER,
        /** O lado ja tem exatamente este olho (mesmo tipo, dono e origem). */
        SAME_EYE;

        public boolean ok() {
            return this == OK;
        }

        public String messageKey() {
            return "message.uchiha_ultimate.transplant_" + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** O dono informado e permitido para o tipo do olho? */
    public static boolean ownerAllowed(Eye eye) {
        switch (eye.type) {
            case MANGEKYO:
            case ETERNAL:
                return eye.owner.isEmpty() || Owners.isMangekyouOwner(eye.owner);
            case RINNEGAN:
                return eye.owner.isEmpty() || Owners.PAIN.equals(eye.owner);
            default:
                return eye.owner.isEmpty();
        }
    }

    /**
     * Pode instalar {@code incoming} no lado {@code side}? Nao muda nada.
     * Mistura de familias (Sharingan + Byakugan, Mangekyou + Rinnegan...) e permitida: o NarutoTo ja conhece esses
     * estados e o resto do sistema ({@link EyeRules#sanitize}, EyeService#enforce) mantem os poderes coerentes.
     */
    public static Verdict check(EyeData data, EyeSide side, @Nullable Eye incoming) {
        if (incoming == null || incoming.type == EyeType.REMOVED) return Verdict.NOT_AN_EYE;
        if (!ownerAllowed(incoming)) return Verdict.INVALID_OWNER;
        Eye adapted = EyeRules.adapt(data, incoming);
        Eye current = data.get(side);
        if (current.type != EyeType.REMOVED && current.sameEye(adapted)) return Verdict.SAME_EYE;
        return Verdict.OK;
    }

    /** O que uma instalacao fez (ou fara). */
    public record Outcome(Eye installed, Eye replaced, boolean curedBlindness, boolean clearedSideBlindness) {}

    /**
     * Aplica a instalacao sobre os dados (assume {@link #check} == OK): adapta o Mangekyou ao Eterno desbloqueado,
     * grava o olho, registra o historico, resolve a cegueira (qualquer Sharingan devolve a visao; um olho novo
     * tambem encerra a cegueira do proprio lado) e repara qualquer estado impossivel. NAO desbloqueia Eterno/Rinne:
     * isso e feito por {@link EyeRules#applyEternal}/{@link EyeRules#applyRinne} no passo de normalizacao.
     */
    public static Outcome apply(EyeData data, EyeSide side, Eye incoming) {
        Eye adapted = EyeRules.adapt(data, incoming);
        Eye replaced = data.get(side);
        data.set(side, adapted);
        data.recordEye(adapted);
        boolean cured = EyeRules.cures(adapted) && EyeRules.cureBlindness(data);
        boolean sideCleared = EyeRules.clearBlindSide(data, side);
        EyeRules.sanitize(data);
        return new Outcome(adapted, replaced, cured, sideCleared);
    }

    /** Remove o olho do lado (orbita vazia). Devolve o olho retirado. O historico nunca perde nada. */
    public static Eye remove(EyeData data, EyeSide side) {
        Eye removed = data.get(side);
        data.recordEye(removed);
        data.set(side, Eye.REMOVED);
        EyeRules.clearBlindSide(data, side);
        EyeRules.sanitize(data);
        return removed;
    }

    /** Previsao para a interface (sobre uma COPIA; nunca altera {@code data}). */
    public record Preview(Verdict verdict, Eye result, Eye replaced, boolean curesBlindness, boolean becomesEternal,
                          boolean unlocksEternal, boolean unlocksRinne, int levelBefore, int levelAfter) {}

    public static Preview preview(EyeData data, EyeSide side, @Nullable Eye incoming) {
        Verdict verdict = check(data, side, incoming);
        if (!verdict.ok()) {
            return new Preview(verdict, data.get(side), data.get(side), false, false, false, false,
                    data.sharinganLevel(), data.sharinganLevel());
        }
        EyeData copy = data.copy();
        boolean eternalBefore = copy.eternalUnlocked;
        boolean rinneBefore = copy.rinneUnlocked;
        int before = copy.sharinganLevel();
        Outcome out = apply(copy, side, incoming);
        EyeRules.applyEternal(copy);
        EyeRules.applyRinne(copy);
        boolean becomesEternal = incoming.type == EyeType.MANGEKYO && out.installed().type == EyeType.ETERNAL;
        return new Preview(verdict, copy.get(side), out.replaced(), out.curedBlindness(), becomesEternal,
                !eternalBefore && copy.eternalUnlocked, !rinneBefore && copy.rinneUnlocked, before, copy.sharinganLevel());
    }
}
