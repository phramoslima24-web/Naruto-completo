package com.uchihaultimate.eyes;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;

/**
 * Um olho: tipo + dono original (usado pelo Mangekyou para escolher a textura) + origem do transplante. Imutavel.
 *
 * <p>{@code origin} registra DE ONDE o olho veio (ver {@link EyeOrigin}): vazio = olho natural do proprio jogador ou
 * origem desconhecida; {@code player:<uuid>:<nome>} = retirado de um jogador; {@code npc:<entidade>} = extraido de um
 * cadaver. A origem e informativa (interface/tooltip/API): NAO participa de {@link #equals}, que continua sendo
 * "mesmo tipo e mesmo dono". Use {@link #sameEye} quando a origem tambem importa.
 */
public final class Eye {
    public static final Eye NORMAL = new Eye(EyeType.NORMAL, "", "");
    public static final Eye REMOVED = new Eye(EyeType.REMOVED, "", "");

    public final EyeType type;
    public final String owner;
    public final String origin;

    public Eye(EyeType type, String owner) {
        this(type, owner, "");
    }

    public Eye(EyeType type, String owner, String origin) {
        this.type = type == null ? EyeType.NORMAL : type;
        this.owner = owner == null ? "" : owner;
        this.origin = origin == null ? "" : origin;
    }

    public static Eye of(EyeType type) {
        return type == EyeType.NORMAL ? NORMAL : type == EyeType.REMOVED ? REMOVED : new Eye(type, "", "");
    }

    /** Mesmo olho com outra origem (retorna {@code this} se nada muda). */
    public Eye withOrigin(String newOrigin) {
        String o = newOrigin == null ? "" : newOrigin;
        return o.equals(origin) ? this : new Eye(type, owner, o);
    }

    /** Mesmo olho com outro tipo (usado nas evolucoes: dono e origem sao preservados). */
    public Eye withType(EyeType newType) {
        return newType == type ? this : new Eye(newType, owner, origin);
    }

    public boolean hasOrigin() {
        return !origin.isEmpty();
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.id);
        if (!owner.isEmpty()) tag.putString("Owner", owner);
        if (!origin.isEmpty()) tag.putString("Origin", origin);
        return tag;
    }

    public static Eye fromTag(CompoundTag tag) {
        if (tag == null || !tag.contains("Type")) return NORMAL;
        return new Eye(EyeType.byId(tag.getString("Type")), tag.getString("Owner"), tag.getString("Origin"));
    }

    /** Igualdade de TIPO + DONO (a origem e ignorada). */
    @Override
    public boolean equals(Object o) {
        return o instanceof Eye e && e.type == type && e.owner.equals(owner);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, owner);
    }

    /** Igualdade completa: tipo, dono E origem. */
    public boolean sameEye(Eye other) {
        return other != null && equals(other) && origin.equals(other.origin);
    }

    @Override
    public String toString() {
        return type.id + (owner.isEmpty() ? "" : "(" + owner + ")") + (origin.isEmpty() ? "" : "<" + origin + ">");
    }
}
