package com.uchihaultimate.core;

import com.uchihaultimate.eyes.Eye;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * Persistencia do {@link EyeData}. Os dados ficam nos dados persistentes do jogador ({@code Entity#getPersistentData},
 * gravados junto com o jogador no mundo: sobrevivem a sair/entrar e a reiniciar o servidor) e sao copiados
 * EXPLICITAMENTE para o novo corpo em {@code PlayerEvent.Clone} (morte e retorno do End), ver {@code EyeEvents}.
 *
 * Toda mudanca passa por {@link #save}: nunca ha estado so em memoria no servidor.
 */
public final class EyeStore {
    private EyeStore() {}

    /** Chave do NBT central no jogador. */
    public static final String KEY = "uchiha_ultimate_eyes";

    // chaves LEGADAS (addons antigos): lidas uma unica vez para migrar saves existentes, nunca escritas por aqui
    private static final String LEGACY_EYES = "edotensei_eyes";
    private static final String LEGACY_MK_EYES = "mkaddon_eyes";
    private static final String LEGACY_MK_ACTIVE = "mkaddon_implant";
    private static final String LEGACY_MK_AWAKENED = "mkaddon_awakened";
    private static final String LEGACY_MK_BLIND = "mkaddon_blind_mask";

    /** Carrega o estado do jogador (servidor). Nunca retorna null; jogador novo = olhos comuns. */
    public static EyeData load(Player player) {
        CompoundTag root = player.getPersistentData();
        if (root.contains(KEY, 10)) return EyeData.fromTag(root.getCompound(KEY));
        EyeData migrated = migrateLegacy(root);
        return migrated != null ? migrated : new EyeData();
    }

    public static void save(Player player, EyeData data) {
        player.getPersistentData().put(KEY, data.toTag());
    }

    /** Copia o estado para o novo corpo (morte / End). Chamado em PlayerEvent.Clone. */
    public static void copyOnClone(Player original, Player clone) {
        CompoundTag from = original.getPersistentData();
        if (from.contains(KEY, 10)) {
            clone.getPersistentData().put(KEY, from.getCompound(KEY).copy());
        } else {
            // jogador que ainda nao tinha o NBT novo: leva os legados para a migracao acontecer no novo corpo
            CompoundTag to = clone.getPersistentData();
            for (String k : new String[] {LEGACY_EYES, LEGACY_MK_EYES, LEGACY_MK_ACTIVE, LEGACY_MK_AWAKENED, LEGACY_MK_BLIND, "uhe_data"}) {
                if (from.contains(k)) to.put(k, from.get(k).copy());
            }
        }
    }

    /**
     * Migra (uma vez) os dados dos addons "Extracao de Olhos" e "Mangekyou" antigos. Melhor esforco: olhos e historico
     * do Extracao de Olhos, implantes/cegueira do Mangekyou. Retorna null se nao ha nada a migrar.
     */
    @Nullable
    private static EyeData migrateLegacy(CompoundTag root) {
        boolean any = root.contains(LEGACY_EYES, 10) || root.contains(LEGACY_MK_EYES) || root.contains(LEGACY_MK_ACTIVE);
        if (!any) return null;
        EyeData d = new EyeData();
        if (root.contains(LEGACY_EYES, 10)) {
            CompoundTag old = root.getCompound(LEGACY_EYES);
            d.left = Eye.fromTag(old.getCompound("Left"));
            d.right = Eye.fromTag(old.getCompound("Right"));
            d.initialized = old.getBoolean("Init");
            d.grantedMangekyo = old.getBoolean("GrantedM");
            d.grantedSharingan = old.getBoolean("GrantedS");
            d.grantedByakugan = old.getBoolean("GrantedB");
            d.grantedRinnegan = old.getBoolean("GrantedR");
            d.nativeSharingan = old.getBoolean("NativeS");
            d.nativeByakugan = old.getBoolean("NativeB");
            d.eternalUnlocked = old.getBoolean("EternalUnlocked");
            d.rinneUnlocked = old.getBoolean("RinneUnlocked");
            for (String id : old.getString("EverEyes").split(",")) {
                id = id.trim();
                if (Owners.isMangekyouOwner(id)) d.record(Owners.historyMangekyou(id));
                else if (id.equals("byakugan")) d.record(Owners.H_BYAKUGAN);
                else if (id.equals("rinnegan")) d.record(Owners.H_RINNEGAN);
            }
        }
        String first = "";
        for (String id : root.getString(LEGACY_MK_EYES).split(",")) {
            id = id.trim();
            if (Owners.isMangekyouOwner(id)) {
                d.record(Owners.historyMangekyou(id));
                if (first.isEmpty()) first = id;
            }
        }
        String active = root.getString(LEGACY_MK_ACTIVE);
        if (Owners.isMangekyouOwner(active) || "rinne".equals(active)) d.activeEye = active;
        if (root.getBoolean(LEGACY_MK_AWAKENED) || !first.isEmpty()) {
            d.awakened = true;
            d.awakenedOwner = first; // melhor esforco: o primeiro olho que o jogador teve
        }
        d.blindMask = root.getInt(LEGACY_MK_BLIND) & 3;
        d.recordEye(d.left);
        d.recordEye(d.right);
        return d;
    }
}
