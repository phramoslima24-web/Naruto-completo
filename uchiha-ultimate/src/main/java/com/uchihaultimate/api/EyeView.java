package com.uchihaultimate.api;

import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.Owners;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeType;
import java.util.Set;

/**
 * Visao IMUTAVEL e ESTAVEL do estado de olhos de um jogador. So expoe Strings, inteiros e booleanos (nunca classes
 * internas do Uchiha Ultimate): os proximos addons nao precisam importar nada fora do pacote {@code api}.
 *
 * Tipos de olho (String): "normal", "removed", "byakugan", "sharingan", "mangekyo", "eternal", "rinnegan".
 * Donos (String): "madara", "itachi", "shisui", "sasuke", "obito" (ou "" quando nao ha dono / "pain" no Rinnegan do Pain).
 * Lado: {@link #LEFT} / {@link #RIGHT} (bits da mascara de cegueira: 1 = esquerdo, 2 = direito).
 */
public final class EyeView {
    public static final int LEFT = 1;
    public static final int RIGHT = 2;

    private final EyeData d;
    private final Set<String> history;

    public EyeView(EyeData data) {
        this.d = data.copy(); // copia defensiva: a visao nunca muda depois de criada
        this.history = Set.copyOf(this.d.history());
    }

    // ---- olhos instalados
    public String leftType() { return d.left.type.id; }
    public String leftOwner() { return d.left.owner; }
    public String rightType() { return d.right.type.id; }
    public String rightOwner() { return d.right.owner; }

    /** Origem registrada do olho (ver docs/PARTE6): "" | "player:&lt;uuid&gt;:&lt;nome&gt;" | "npc:&lt;entidade&gt;". */
    public String leftOrigin() { return d.left.origin; }
    public String rightOrigin() { return d.right.origin; }
    public String origin(int side) { return (side == RIGHT ? d.right : d.left).origin; }

    public String type(int side) { return (side == RIGHT ? d.right : d.left).type.id; }
    public String owner(int side) { return (side == RIGHT ? d.right : d.left).owner; }

    /** Algum olho INSTALADO e Mangekyou (ou Eterno) do dono informado? */
    public boolean hasMangekyou(String owner) {
        return match(d.left, owner) || match(d.right, owner);
    }

    /** Qualquer Mangekyou (comum ou Eterno) instalado. */
    public boolean hasAnyMangekyou() {
        return EyeData.isMangekyouEye(d.left) || EyeData.isMangekyouEye(d.right);
    }

    /** Algum olho instalado e Mangekyou Eterno. */
    public boolean hasEternalEye() {
        return d.left.type == EyeType.ETERNAL || d.right.type == EyeType.ETERNAL;
    }

    public boolean hasSharingan() { return d.has(EyeType.SHARINGAN) || hasAnyMangekyou(); }
    public boolean hasByakugan() { return d.has(EyeType.BYAKUGAN); }
    public boolean hasRinnegan() { return d.has(EyeType.RINNEGAN); }

    /** Dois olhos Mangekyou DIFERENTES instalados ao mesmo tempo (olhos mistos). */
    public boolean hasMixedMangekyou() {
        return EyeData.isMangekyouEye(d.left) && EyeData.isMangekyouEye(d.right) && !d.left.owner.equals(d.right.owner);
    }

    private static boolean match(Eye eye, String owner) {
        return EyeData.isMangekyouEye(eye) && eye.owner.equals(owner);
    }

    // ---- evolucoes permanentes
    /** O primeiro despertar (sorteio) ja aconteceu? */
    public boolean isMangekyouAwakened() { return d.awakened; }
    /** Resultado PERMANENTE do sorteio inicial ("" se ainda nao sorteou). */
    public String awakeningResult() { return d.awakenedOwner; }
    /** Mangekyou Eterno desbloqueado (todo Mangekyou atual e futuro e Eterno). */
    public boolean isEternalUnlocked() { return d.eternalUnlocked; }
    /** Rinne Sharingan liberado. */
    public boolean isRinneSharinganUnlocked() { return d.rinneUnlocked; }

    // ---- cegueira
    public int blindMask() { return d.blindMask; }
    public boolean isBlind(int side) { return (d.blindMask & side) != 0; }
    public boolean isBlind() { return d.blindMask != 0; }

    // ---- historico permanente
    /** Chaves do historico: "sharingan", "byakugan", "rinnegan", "mangekyou:<dono>". */
    public Set<String> history() { return history; }
    public boolean everHadMangekyou(String owner) { return history.contains(Owners.historyMangekyou(owner)); }
    public boolean everHad(String key) { return history.contains(key); }

    /** Olho ativo (define o Susanoo): dono do Mangekyou, "rinne" ou "" . */
    public String activeEye() { return com.uchihaultimate.core.EyeRules.resolveActive(d); }
}
