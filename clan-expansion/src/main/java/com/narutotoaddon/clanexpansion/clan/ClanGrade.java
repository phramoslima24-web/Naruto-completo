package com.narutotoaddon.clanexpansion.clan;

import net.minecraft.network.chat.Component;

/** Graduacoes dentro do cla (hierarquia). Genin a Jounin espelham o rank do NarutoTo. */
public enum ClanGrade {
    MEMBRO("membro"), GENIN("genin"), CHUNIN("chunin"), JOUNIN("jounin"), ANCIAO("anciao"), LIDER("lider");

    public final String id;

    ClanGrade(String id) {
        this.id = id;
    }

    public int level() {
        return ordinal();
    }

    public boolean atLeast(ClanGrade other) {
        return ordinal() >= other.ordinal();
    }

    public Component display() {
        return Component.translatable("grade.narutoto_clanexpansion." + id);
    }

    public static ClanGrade byLevel(int lvl) {
        ClanGrade[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, lvl))];
    }
}
