package com.narutotoaddon.clanexpansion.mission;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import net.minecraft.network.chat.Component;

/** Definicao imutavel de uma missao de cla. */
public record MissionDef(String id, Clan clan, ClanGrade minGrade, MissionType type, String target,
                         int count, int money, int rep) {

    public Component name() {
        return Component.translatable("mission.narutoto_clanexpansion." + id + ".name");
    }

    public Component description() {
        return Component.translatable("mission.narutoto_clanexpansion." + id + ".desc");
    }
}
