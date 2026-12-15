package com.narutotoaddon.clanexpansion.npc;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanCapability;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.clan.ClanWorldData;
import com.narutotoaddon.clanexpansion.mission.MissionDef;
import com.narutotoaddon.clanexpansion.mission.MissionManager;
import com.narutotoaddon.clanexpansion.mission.Missions;
import com.narutotoaddon.clanexpansion.tech.ClanTechniques;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.List;

/** Dialogos e servicos dos NPCs de cla (missoes, treinamento, lideranca). Restritos por hierarquia. */
public final class NpcInteraction {
    private NpcInteraction() {}

    private static void say(ServerPlayer p, ClanNpcEntity npc, Component text) {
        p.sendSystemMessage(Component.translatable("npc.narutoto_clanexpansion.say", npc.getDisplayName(), text));
    }

    private static void say(ServerPlayer p, ClanNpcEntity npc, String key, Object... args) {
        say(p, npc, Component.translatable(key, args));
    }

    public static void interact(ClanNpcEntity npc, ServerPlayer p) {
        Clan clan = npc.getClan();
        Clan own = ClanCapability.get(p).clan();

        if (ClanService.isTraitorOf(p, clan)) {
            say(p, npc, "npc.narutoto_clanexpansion.dialog.traitor");
            npc.setTarget(p);
            return;
        }
        if (own != clan) {
            say(p, npc, "npc.narutoto_clanexpansion.dialog.stranger", clan.displayName());
            return;
        }

        switch (npc.getRole()) {
            case MISSION_GIVER -> missionBoard(npc, p, clan);
            case TRAINER -> training(npc, p, clan);
            case LEADER -> leaderTalk(npc, p, clan);
            case ELDER -> elderTalk(npc, p, clan);
            default -> smallTalk(npc, p, clan);
        }
    }

    private static void smallTalk(ClanNpcEntity npc, ServerPlayer p, Clan clan) {
        int n = 1 + npc.getRandom().nextInt(4);
        say(p, npc, "npc.narutoto_clanexpansion.dialog." + clan.id + "." + n);
        if (npc.getRelType() > 0 && !npc.getRelName().isEmpty()) {
            p.sendSystemMessage(Component.translatable("npc.narutoto_clanexpansion.relation." + npc.getRelType(), npc.getRelName())
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    private static void missionBoard(ClanNpcEntity npc, ServerPlayer p, Clan clan) {
        ClanPlayerData d = ClanCapability.get(p);
        if (MissionManager.tryDeliver(p)) return;
        if (!d.activeMission.isEmpty()) {
            say(p, npc, "npc.narutoto_clanexpansion.mission_active");
            p.sendSystemMessage(ClanService.button("ui.narutoto_clanexpansion.abandon", "/clan abandonar", ChatFormatting.RED));
            return;
        }
        List<MissionDef> list = MissionManager.available(p);
        if (list.isEmpty()) {
            say(p, npc, "npc.narutoto_clanexpansion.mission_none");
            return;
        }
        say(p, npc, "npc.narutoto_clanexpansion.mission_intro");
        for (MissionDef def : list) {
            p.sendSystemMessage(Component.translatable("ui.narutoto_clanexpansion.mission_line",
                    def.name().copy().withStyle(ChatFormatting.GOLD), def.description(), def.money(), def.rep(), def.minGrade().display()));
            p.sendSystemMessage(Component.literal("  ")
                    .append(ClanService.button("ui.narutoto_clanexpansion.accept", "/clan aceitar " + def.id(), ChatFormatting.GREEN))
                    .append(Component.literal("  "))
                    .append(ClanService.button("ui.narutoto_clanexpansion.decline", "/clan recusar " + def.id(), ChatFormatting.RED)));
        }
    }

    private static void training(ClanNpcEntity npc, ServerPlayer p, Clan clan) {
        ClanPlayerData d = ClanCapability.get(p);
        long now = p.serverLevel().getGameTime();
        if (d.trainReadyAt > now) {
            long minutes = Math.max(1L, (d.trainReadyAt - now) / 1200L);
            say(p, npc, "npc.narutoto_clanexpansion.train_wait", minutes);
            return;
        }
        d.trainReadyAt = now + 6000L;
        switch (clan) {
            case UCHIHA -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 3600, 0));
            }
            case UZUMAKI -> {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 1200, 0));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 3600, 0));
            }
            case HYUGA -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 3600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 3600, 0));
            }
            case NARA -> {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 3600, 1));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 3600, 0));
            }
        }
        ClanService.addReputation(p, 2, "treino");
        say(p, npc, "npc.narutoto_clanexpansion.train_done." + clan.id);
        p.sendSystemMessage(Component.translatable("npc.narutoto_clanexpansion.train_techniques",
                ClanTechniques.availableFor(p, clan).size()).withStyle(ChatFormatting.GRAY));
    }

    private static void leaderTalk(ClanNpcEntity npc, ServerPlayer p, Clan clan) {
        ClanPlayerData d = ClanCapability.get(p);
        ClanGrade grade = ClanService.gradeOf(p, clan);
        say(p, npc, "npc.narutoto_clanexpansion.leader_welcome", grade.display(), ClanService.repTitle(d.reputation));

        if (grade == ClanGrade.JOUNIN && d.reputation >= ClanService.ELDER_REP && ClanService.isJounin(p)) {
            d.elder = true;
            ClanService.tickPlayer(p);
            say(p, npc, "npc.narutoto_clanexpansion.leader_promote");
            return;
        }
        if (grade == ClanGrade.ANCIAO && d.reputation >= ClanService.LEADER_REP) {
            ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
            if (s.leader == null) {
                say(p, npc, "npc.narutoto_clanexpansion.leader_offer");
                p.sendSystemMessage(ClanService.button("ui.narutoto_clanexpansion.take_leadership", "/clan assumir", ChatFormatting.GOLD));
                return;
            }
        }
        if (grade.level() < ClanGrade.JOUNIN.level()) {
            say(p, npc, "npc.narutoto_clanexpansion.leader_hint_rank");
        } else if (grade == ClanGrade.JOUNIN) {
            say(p, npc, "npc.narutoto_clanexpansion.leader_hint_elder", ClanService.ELDER_REP);
        } else if (grade == ClanGrade.ANCIAO) {
            say(p, npc, "npc.narutoto_clanexpansion.leader_hint_leader", ClanService.LEADER_REP);
        }
    }

    private static void elderTalk(ClanNpcEntity npc, ServerPlayer p, Clan clan) {
        say(p, npc, "npc.narutoto_clanexpansion.elder_talk." + clan.id);
        p.sendSystemMessage(Component.translatable("npc.narutoto_clanexpansion.elder_techniques")
                .withStyle(ChatFormatting.GRAY));
        if (ClanService.isJounin(p)) {
            p.sendSystemMessage(Component.translatable("npc.narutoto_clanexpansion.elder_special",
                    Missions.EXTERMINIO_GOAL).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }
}
