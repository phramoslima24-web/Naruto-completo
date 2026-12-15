package com.narutotoaddon.clanexpansion.mission;

public enum MissionType {
    /** Derrotar monstros hostis em geral. */
    HUNT_MONSTER,
    /** Derrotar um tipo especifico de criatura (campo target = id da entidade). */
    HUNT_TYPE,
    /** Entregar itens ao NPC de missoes (campo target = id do item). */
    DELIVER,
    /** Missao especial: extermino do proprio cla. */
    EXTERMINATE_CLAN,
    /** Missao especial do lider: revolta contra Konoha. */
    REVOLT
}
