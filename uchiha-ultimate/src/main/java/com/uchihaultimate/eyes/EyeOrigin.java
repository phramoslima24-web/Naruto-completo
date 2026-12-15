package com.uchihaultimate.eyes;

import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Formato (String) do REGISTRO DE ORIGEM de um olho. Classe pura (sem Minecraft), facil de testar.
 *
 * <pre>
 *   ""                                 olho natural / origem desconhecida
 *   "player:&lt;uuid&gt;:&lt;nome&gt;"         retirado de um jogador (P / SHIFT+P)
 *   "npc:&lt;namespace:entidade&gt;"          extraido de um cadaver (ex.: npc:narutoto:itachi_npc)
 * </pre>
 */
public final class EyeOrigin {
    private EyeOrigin() {}

    public static final String PLAYER = "player:";
    public static final String NPC = "npc:";

    public static String ofPlayer(UUID id, String name) {
        return PLAYER + id + ":" + (name == null ? "" : name.replace(':', '_'));
    }

    public static String ofEntity(String entityId) {
        return entityId == null || entityId.isEmpty() ? "" : NPC + entityId;
    }

    public static boolean isPlayer(String origin) {
        return origin != null && origin.startsWith(PLAYER) && playerId(origin) != null;
    }

    public static boolean isNpc(String origin) {
        return origin != null && origin.startsWith(NPC) && origin.length() > NPC.length();
    }

    /** UUID do jogador de origem, ou null se a origem nao for de jogador (ou estiver corrompida). */
    @Nullable
    public static UUID playerId(String origin) {
        if (origin == null || !origin.startsWith(PLAYER)) return null;
        String rest = origin.substring(PLAYER.length());
        int sep = rest.indexOf(':');
        String raw = sep < 0 ? rest : rest.substring(0, sep);
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Nome a mostrar: nome do jogador, id da entidade ou "" (desconhecida). */
    public static String displayName(String origin) {
        if (isPlayer(origin)) {
            String rest = origin.substring(PLAYER.length());
            int sep = rest.indexOf(':');
            return sep < 0 || sep == rest.length() - 1 ? "?" : rest.substring(sep + 1);
        }
        if (isNpc(origin)) return origin.substring(NPC.length());
        return "";
    }

    /** O olho veio do proprio jogador? */
    public static boolean isFrom(String origin, UUID player) {
        UUID id = playerId(origin);
        return id != null && id.equals(player);
    }

    /** Sanitiza um valor vindo de NBT de item (que pode ter sido editado): so aceita os formatos acima. */
    public static String clean(@Nullable String origin) {
        if (origin == null || origin.isEmpty() || origin.length() > 160) return "";
        if (isPlayer(origin) || isNpc(origin)) return origin;
        return "";
    }
}
