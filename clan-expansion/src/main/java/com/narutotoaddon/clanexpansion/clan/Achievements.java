package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Concessao automatica de conquistas (advancements em data/.../advancements). */
public final class Achievements {
    public static final String JOIN = "join_clan";
    public static final String JOUNIN = "jonin_rank";
    public static final String LEADER = "clan_leader";
    public static final String MISSIONS = "clan_missions";
    public static final String TRAITOR = "traitor";
    public static final String REVOLT = "revolt";

    private Achievements() {}

    public static void award(ServerPlayer player, String id) {
        try {
            Advancement adv = player.server.getAdvancements().getAdvancement(new ResourceLocation(ClanExpansionMod.MODID, id));
            if (adv == null) return;
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
            if (progress.isDone()) return;
            for (String criterion : progress.getRemainingCriteria()) {
                player.getAdvancements().award(adv, criterion);
                break;
            }
        } catch (Throwable t) {
            ClanExpansionMod.LOGGER.warn("[ClanExpansion] Falha ao conceder conquista {}: {}", id, t.toString());
        }
    }
}
