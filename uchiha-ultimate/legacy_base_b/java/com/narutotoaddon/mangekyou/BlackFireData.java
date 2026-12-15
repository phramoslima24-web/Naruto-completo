package com.narutotoaddon.mangekyou;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Lembra onde existe fogo preto em cada dimensao E QUEM CRIOU cada chama (dono = UUID do jogador; vazio = chama sem
 * dono, como as de NPCs ou de versoes antigas). E isso que permite o Shift + Amaterasu apagar so as chamas do proprio
 * jogador, inclusive em chunks descarregados e depois de reiniciar o servidor.
 */
public class BlackFireData extends SavedData {
    private static final String NAME = "mkaddon_black_fire";
    private static final String NO_OWNER = "";
    /** posicao -> UUID do dono em texto ("" = sem dono). */
    private final Map<Long, String> positions = new HashMap<>();

    public static BlackFireData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BlackFireData::load, BlackFireData::new, NAME);
    }

    public static BlackFireData load(CompoundTag tag) {
        BlackFireData d = new BlackFireData();
        long[] pos = tag.getLongArray("pos");
        ListTag owners = tag.getList("owner", 8); // 8 = String; ausente em saves antigos -> chamas sem dono
        for (int i = 0; i < pos.length; i++) {
            d.positions.put(pos[i], i < owners.size() ? owners.getString(i) : NO_OWNER);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        long[] pos = new long[positions.size()];
        ListTag owners = new ListTag();
        int i = 0;
        for (Map.Entry<Long, String> en : positions.entrySet()) {
            pos[i++] = en.getKey();
            owners.add(StringTag.valueOf(en.getValue()));
        }
        tag.putLongArray("pos", pos);
        tag.put("owner", owners);
        return tag;
    }

    /** Registra uma chama sem sobrescrever o dono se a posicao ja estiver registrada. */
    public void add(BlockPos pos) {
        if (positions.putIfAbsent(pos.asLong(), NO_OWNER) == null) setDirty();
    }

    public void setOwner(BlockPos pos, @Nullable UUID owner) {
        String v = owner == null ? NO_OWNER : owner.toString();
        if (!v.equals(positions.put(pos.asLong(), v))) setDirty();
    }

    public void remove(BlockPos pos) {
        if (positions.remove(pos.asLong()) != null) setDirty();
    }

    /** Total de chamas deste dono (limite por jogador). */
    public int countOwned(UUID owner) {
        String v = owner.toString();
        int n = 0;
        for (String o : positions.values()) if (o.equals(v)) n++;
        return n;
    }

    /** Posicoes das chamas deste dono (copia, segura para iterar enquanto remove). */
    public List<BlockPos> ownedBy(UUID owner) {
        String v = owner.toString();
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<Long, String> en : positions.entrySet()) if (en.getValue().equals(v)) out.add(BlockPos.of(en.getKey()));
        return out;
    }

    /** Posicoes das chamas SEM dono (NPCs / saves antigos). */
    public List<BlockPos> unowned() {
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<Long, String> en : positions.entrySet()) if (en.getValue().isEmpty()) out.add(BlockPos.of(en.getKey()));
        return out;
    }
}
