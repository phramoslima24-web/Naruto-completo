package com.narutotoaddon.clanexpansion.tech;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import net.minecraft.network.chat.Component;

/** Tecnicas exclusivas de cada cla (usadas por /clan tecnica <id>). */
public enum ClanTechnique {
    KATON_GOUKAKYUU("katon_goukakyuu", Clan.UCHIHA, ClanGrade.CHUNIN, 50, 200, 150),
    TSUKUYOMI_MENOR("tsukuyomi_menor", Clan.UCHIHA, ClanGrade.JOUNIN, 150, 600, 300),
    SHARINGAN_LEITURA("sharingan_leitura", Clan.UCHIHA, ClanGrade.GENIN, 0, 400, 50),

    FUIN_CONTENCAO("fuin_contencao", Clan.UZUMAKI, ClanGrade.GENIN, 0, 300, 100),
    CORRENTE_CHAKRA("corrente_chakra", Clan.UZUMAKI, ClanGrade.CHUNIN, 60, 400, 150),
    SELO_BARREIRA("selo_barreira", Clan.UZUMAKI, ClanGrade.JOUNIN, 150, 900, 300),

    BYAKUGAN("byakugan", Clan.HYUGA, ClanGrade.GENIN, 0, 600, 50),
    KAITEN("kaiten", Clan.HYUGA, ClanGrade.CHUNIN, 60, 300, 150),
    HAKKE_64("hakke_64", Clan.HYUGA, ClanGrade.JOUNIN, 150, 500, 300),

    KAGEMANE("kagemane", Clan.NARA, ClanGrade.GENIN, 0, 300, 100),
    KAGE_KUBISHIBARI("kage_kubishibari", Clan.NARA, ClanGrade.CHUNIN, 60, 500, 200),
    KAGENUI("kagenui", Clan.NARA, ClanGrade.JOUNIN, 150, 400, 250);

    public final String id;
    public final Clan clan;
    public final ClanGrade minGrade;
    public final int minRep;
    public final int cooldownTicks;
    public final int chakra;

    ClanTechnique(String id, Clan clan, ClanGrade minGrade, int minRep, int cooldownTicks, int chakra) {
        this.id = id;
        this.clan = clan;
        this.minGrade = minGrade;
        this.minRep = minRep;
        this.cooldownTicks = cooldownTicks;
        this.chakra = chakra;
    }

    public Component display() {
        return Component.translatable("tech.narutoto_clanexpansion." + id + ".name");
    }

    public Component description() {
        return Component.translatable("tech.narutoto_clanexpansion." + id + ".desc");
    }

    public static ClanTechnique byId(String id) {
        for (ClanTechnique t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
