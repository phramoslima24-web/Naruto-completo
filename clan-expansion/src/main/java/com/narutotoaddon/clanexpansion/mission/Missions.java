package com.narutotoaddon.clanexpansion.mission;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Catalogo de missoes de cla. Os textos ficam em assets/.../lang/*.json (mission.<id>.name / .desc). */
public final class Missions {
    public static final String EXTERMINIO = "exterminio";
    public static final String REVOLTA = "revolta";
    public static final int EXTERMINIO_GOAL = 30;
    public static final int REVOLTA_GOAL = 40;
    public static final int COOLDOWN_TICKS = 12000;

    private static final List<MissionDef> ALL = new ArrayList<>();

    static {
        add("uchiha_patrulha", Clan.UCHIHA, ClanGrade.MEMBRO, MissionType.HUNT_MONSTER, "", 15, 100, 25);
        add("uchiha_carvao", Clan.UCHIHA, ClanGrade.GENIN, MissionType.DELIVER, "minecraft:coal", 32, 150, 30);
        add("uchiha_vigilia", Clan.UCHIHA, ClanGrade.CHUNIN, MissionType.HUNT_TYPE, "minecraft:spider", 12, 250, 40);
        add("uchiha_olho_vigilante", Clan.UCHIHA, ClanGrade.JOUNIN, MissionType.HUNT_MONSTER, "", 40, 500, 80);

        add("uzumaki_papel_selo", Clan.UZUMAKI, ClanGrade.MEMBRO, MissionType.DELIVER, "minecraft:paper", 24, 100, 25);
        add("uzumaki_selamento", Clan.UZUMAKI, ClanGrade.GENIN, MissionType.HUNT_TYPE, "minecraft:zombie", 20, 150, 30);
        add("uzumaki_correntes", Clan.UZUMAKI, ClanGrade.CHUNIN, MissionType.DELIVER, "minecraft:iron_ingot", 16, 250, 40);
        add("uzumaki_guardiao", Clan.UZUMAKI, ClanGrade.JOUNIN, MissionType.HUNT_MONSTER, "", 40, 500, 80);

        add("hyuga_palma_gentil", Clan.HYUGA, ClanGrade.MEMBRO, MissionType.HUNT_MONSTER, "", 15, 100, 25);
        add("hyuga_vigia", Clan.HYUGA, ClanGrade.GENIN, MissionType.HUNT_TYPE, "minecraft:skeleton", 15, 150, 30);
        add("hyuga_ervas", Clan.HYUGA, ClanGrade.CHUNIN, MissionType.DELIVER, "minecraft:sweet_berries", 24, 250, 40);
        add("hyuga_ponto_cego", Clan.HYUGA, ClanGrade.JOUNIN, MissionType.HUNT_MONSTER, "", 40, 500, 80);

        add("nara_couro", Clan.NARA, ClanGrade.MEMBRO, MissionType.DELIVER, "minecraft:leather", 12, 100, 25);
        add("nara_estrategia", Clan.NARA, ClanGrade.GENIN, MissionType.HUNT_TYPE, "minecraft:creeper", 8, 150, 30);
        add("nara_polvora", Clan.NARA, ClanGrade.CHUNIN, MissionType.DELIVER, "minecraft:gunpowder", 16, 250, 40);
        add("nara_sombra_noturna", Clan.NARA, ClanGrade.JOUNIN, MissionType.HUNT_MONSTER, "", 40, 500, 80);
    }

    private Missions() {}

    private static void add(String id, Clan clan, ClanGrade grade, MissionType type, String target,
                            int count, int money, int rep) {
        ALL.add(new MissionDef(id, clan, grade, type, target, count, money, rep));
    }

    public static List<MissionDef> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static List<MissionDef> forClan(Clan clan) {
        List<MissionDef> out = new ArrayList<>();
        for (MissionDef d : ALL) {
            if (d.clan() == clan) out.add(d);
        }
        return out;
    }

    public static MissionDef byId(String id) {
        for (MissionDef d : ALL) {
            if (d.id().equals(id)) return d;
        }
        return null;
    }

    /** Meta numerica de qualquer missao ativa (inclui especiais). */
    public static int goalOf(String id) {
        if (EXTERMINIO.equals(id)) return EXTERMINIO_GOAL;
        MissionDef d = byId(id);
        return d == null ? 0 : d.count();
    }
}
