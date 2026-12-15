package com.narutotoaddon.clanexpansion.npc;

import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import net.minecraft.network.chat.Component;

/** Papeis dos NPCs de cla. A graduacao define vida, dano e permissoes. */
public enum NpcRole {
    LEADER("leader", ClanGrade.LIDER, 150.0, 10.0),
    ELDER("elder", ClanGrade.ANCIAO, 80.0, 7.0),
    JOUNIN("jounin", ClanGrade.JOUNIN, 50.0, 6.0),
    CHUNIN("chunin", ClanGrade.CHUNIN, 30.0, 4.0),
    GENIN("genin", ClanGrade.GENIN, 24.0, 3.0),
    CIVILIAN("civilian", ClanGrade.MEMBRO, 20.0, 1.0),
    MISSION_GIVER("mission_giver", ClanGrade.JOUNIN, 50.0, 6.0),
    TRAINER("trainer", ClanGrade.JOUNIN, 60.0, 7.0);

    public final String id;
    public final ClanGrade grade;
    public final double health;
    public final double damage;

    NpcRole(String id, ClanGrade grade, double health, double damage) {
        this.id = id;
        this.grade = grade;
        this.health = health;
        this.damage = damage;
    }

    public Component display() {
        return Component.translatable("role.narutoto_clanexpansion." + id);
    }

    public boolean isNinja() {
        return this != CIVILIAN;
    }

    public static NpcRole byOrdinal(int i) {
        NpcRole[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, i))];
    }
}
