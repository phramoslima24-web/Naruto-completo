package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** Os quatro clas. O campo "flag" e o nome da variavel booleana ja existente no NarutoTo. */
public enum Clan {
    UCHIHA("uchiha", "if_show_uchiha", 0xD04040,
            Set.of("uchiha_npc_1", "uchiha_npc_2", "uchiha_npc_3", "itachi_npc", "sasuke_npc")),
    UZUMAKI("uzumaki", "if_show_uzumaki", 0xF0883A, Set.of()),
    HYUGA("hyuga", "if_show_hyuga", 0xA9C4F0, Set.of("hyuga_npc", "neji_npc")),
    NARA("nara", "if_show_nara", 0x5FAF6A, Set.of());

    /** Prefixo da tag que outros addons podem usar para marcar um NPC como membro do cla (ex.: "ce_clan_uchiha"). */
    public static final String TAG_CLAN_PREFIX = "ce_clan_";
    /** Tag que marca um NPC (de qualquer addon) como ninja de Konoha. */
    public static final String TAG_KONOHA_NINJA = "ce_konoha_ninja";

    public final String id;
    public final String flag;
    public final int color;
    private final Set<String> narutotoNpcIds;

    Clan(String id, String flag, int color, Set<String> narutotoNpcIds) {
        this.id = id;
        this.flag = flag;
        this.color = color;
        this.narutotoNpcIds = narutotoNpcIds;
    }

    public MutableComponent displayName() {
        return Component.translatable("clan.narutoto_clanexpansion." + id)
                .withStyle(s -> s.withColor(TextColor.fromRgb(color)));
    }

    public static Clan byId(String id) {
        if (id == null) return null;
        for (Clan c : values()) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    /** Cla ao qual um NPC pertence (NPC do addon ou NPC ja existente do NarutoTo), ou null. */
    public static Clan ofEntity(Entity e) {
        if (e instanceof ClanNpcEntity n) return n.getClan();
        for (Clan c : values()) {
            if (e.getTags().contains(TAG_CLAN_PREFIX + c.id)) return c;
        }
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (key != null && key.getNamespace().equals("narutoto")) {
            for (Clan c : values()) {
                if (c.narutotoNpcIds.contains(key.getPath())) return c;
            }
        }
        return null;
    }
}
