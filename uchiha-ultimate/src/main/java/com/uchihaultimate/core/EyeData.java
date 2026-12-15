package com.uchihaultimate.core;

import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * ESTADO CENTRAL de olhos de um jogador. Tudo que o addon (e os proximos addons, via {@code UchihaUltimateAPI}) precisa saber
 * vive aqui, num unico NBT salvo no jogador: olho esquerdo/direito (tipo + dono), historico permanente, resultado do
 * sorteio, Eterno, Rinne Sharingan e cegueira.
 *
 * Esta classe e PURA (so NBT): nao toca em mundo/rede. A persistencia fica em {@link EyeStore}.
 */
public final class EyeData {
    /** 3 = adiciona a origem (Eye.origin) de cada olho; saves da versao 2 carregam normalmente (origem vazia). */
    public static final int VERSION = 3;

    // ---------------------------------------------------------------- olhos
    public Eye left = Eye.NORMAL;
    public Eye right = Eye.NORMAL;

    // ---------------------------------------------------------------- historico permanente
    /** Tudo que ja foi instalado/obtido alguma vez (chaves de {@link Owners}). Nunca e apagado. */
    private final Set<String> history = new LinkedHashSet<>();

    // ---------------------------------------------------------------- despertar / evolucao
    /** O primeiro despertar (sorteio) ja aconteceu? Nunca volta a false. */
    public boolean awakened;
    /** Resultado do sorteio inicial (madara/itachi/shisui/sasuke/obito). Permanente: nunca e sorteado de novo. */
    public String awakenedOwner = "";
    /** Mangekyou Eterno desbloqueado (todo Mangekyou atual e futuro e Eterno). Permanente. */
    public boolean eternalUnlocked;
    /** Rinne Sharingan liberado. Permanente. */
    public boolean rinneUnlocked;

    // ---------------------------------------------------------------- cegueira (Izanagi / Izanami)
    /** bit 1 = olho esquerdo cego, bit 2 = olho direito cego. */
    public int blindMask;

    // ---------------------------------------------------------------- aparencia / Susanoo
    /** Olho "ativo" preferido (define o Susanoo do personagem). Vazio = automatico. */
    public String activeEye = "";

    // ---------------------------------------------------------------- ponte com o Narutoto (do addon Extracao de Olhos)
    public boolean initialized;
    public boolean grantedMangekyo;
    public boolean grantedSharingan;
    public boolean grantedByakugan;
    public boolean grantedRinnegan;
    public boolean nativeSharingan;
    public boolean nativeByakugan;

    // ================================================================ acesso
    public Eye get(EyeSide side) {
        return side == EyeSide.LEFT ? left : right;
    }

    public void set(EyeSide side, Eye eye) {
        if (side == EyeSide.LEFT) left = eye;
        else right = eye;
    }

    public boolean has(EyeType type) {
        return left.type == type || right.type == type;
    }

    public boolean hasFamily(EyeType.Family family) {
        return left.type.family == family || right.type.family == family;
    }

    /** Maior nivel Sharingan entre os dois olhos (0 = nenhum; 1 Sharingan, 2 Mangekyou, 3 Eterno, 4 Rinnegan). */
    public int sharinganLevel() {
        int level = 0;
        if (left.type.family == EyeType.Family.SHARINGAN) level = Math.max(level, left.type.level);
        if (right.type.family == EyeType.Family.SHARINGAN) level = Math.max(level, right.type.level);
        return level;
    }

    /** Olho Mangekyou ou Mangekyou Eterno. */
    public static boolean isMangekyouEye(Eye eye) {
        return eye.type == EyeType.MANGEKYO || eye.type == EyeType.ETERNAL;
    }

    /** Qualquer olho da familia Sharingan que NAO seja Rinnegan (cura a cegueira). */
    public static boolean isSharinganFamily(Eye eye) {
        return eye.type == EyeType.SHARINGAN || eye.type == EyeType.MANGEKYO || eye.type == EyeType.ETERNAL;
    }

    // ================================================================ historico
    public Set<String> history() {
        return Collections.unmodifiableSet(history);
    }

    public boolean hasHistory(String key) {
        return history.contains(key);
    }

    /** Registra uma aquisicao. Retorna true se era nova. Nunca remove nada. */
    public boolean record(String key) {
        return key != null && !key.isEmpty() && history.add(key);
    }

    /** Registra no historico o que o olho representa. Retorna true se algo novo foi registrado. */
    public boolean recordEye(Eye eye) {
        boolean changed = false;
        switch (eye.type) {
            case SHARINGAN -> changed = record(Owners.H_SHARINGAN);
            case BYAKUGAN -> changed = record(Owners.H_BYAKUGAN);
            case RINNEGAN -> changed = record(Owners.H_RINNEGAN);
            case MANGEKYO, ETERNAL -> {
                changed = record(Owners.H_SHARINGAN);
                if (Owners.isMangekyouOwner(eye.owner)) changed |= record(Owners.historyMangekyou(eye.owner));
            }
            default -> { }
        }
        return changed;
    }

    /** Todos os cinco Mangekyous + Rinnegan ja foram registrados (condicao do Rinne Sharingan; NAO exige Byakugan). */
    public boolean rinneRequirementsMet() {
        for (String owner : Owners.LOTTERY) if (!history.contains(Owners.historyMangekyou(owner))) return false;
        return history.contains(Owners.H_RINNEGAN);
    }

    // ================================================================ serializacao
    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", VERSION);
        tag.put("Left", left.toTag());
        tag.put("Right", right.toTag());
        ListTag hist = new ListTag();
        for (String h : history) hist.add(StringTag.valueOf(h));
        tag.put("History", hist);
        tag.putBoolean("Awakened", awakened);
        tag.putString("AwakenedOwner", awakenedOwner);
        tag.putBoolean("Eternal", eternalUnlocked);
        tag.putBoolean("Rinne", rinneUnlocked);
        tag.putInt("Blind", blindMask & 3);
        tag.putString("Active", activeEye);
        tag.putBoolean("Init", initialized);
        tag.putBoolean("GrantedM", grantedMangekyo);
        tag.putBoolean("GrantedS", grantedSharingan);
        tag.putBoolean("GrantedB", grantedByakugan);
        tag.putBoolean("GrantedR", grantedRinnegan);
        tag.putBoolean("NativeS", nativeSharingan);
        tag.putBoolean("NativeB", nativeByakugan);
        return tag;
    }

    public static EyeData fromTag(CompoundTag tag) {
        EyeData d = new EyeData();
        if (tag == null) return d;
        d.left = Eye.fromTag(tag.getCompound("Left"));
        d.right = Eye.fromTag(tag.getCompound("Right"));
        ListTag hist = tag.getList("History", Tag.TAG_STRING);
        for (int i = 0; i < hist.size(); i++) d.history.add(hist.getString(i));
        d.awakened = tag.getBoolean("Awakened");
        d.awakenedOwner = tag.getString("AwakenedOwner");
        if (!d.awakenedOwner.isEmpty()) d.awakened = true; // um resultado gravado sempre significa "ja sorteou"
        d.eternalUnlocked = tag.getBoolean("Eternal");
        d.rinneUnlocked = tag.getBoolean("Rinne");
        d.blindMask = tag.getInt("Blind") & 3;
        d.activeEye = tag.getString("Active");
        d.initialized = tag.getBoolean("Init");
        d.grantedMangekyo = tag.getBoolean("GrantedM");
        d.grantedSharingan = tag.getBoolean("GrantedS");
        d.grantedByakugan = tag.getBoolean("GrantedB");
        d.grantedRinnegan = tag.getBoolean("GrantedR");
        d.nativeSharingan = tag.getBoolean("NativeS");
        d.nativeByakugan = tag.getBoolean("NativeB");
        // consistencia: olhos instalados sempre estao no historico
        d.recordEye(d.left);
        d.recordEye(d.right);
        EyeRules.sanitize(d); // nunca carrega um estado ocular impossivel (NBT antiga, adulterada ou de outra versao)
        return d;
    }

    public EyeData copy() {
        return fromTag(toTag());
    }

    /** Donos de Mangekyou presentes nos olhos instalados (sem repetir, ordem esquerdo -> direito). */
    public List<String> installedOwners() {
        List<String> out = new ArrayList<>(2);
        for (Eye e : new Eye[] {left, right}) {
            if (isMangekyouEye(e) && Owners.isMangekyouOwner(e.owner) && !out.contains(e.owner)) out.add(e.owner);
        }
        return out;
    }
}
