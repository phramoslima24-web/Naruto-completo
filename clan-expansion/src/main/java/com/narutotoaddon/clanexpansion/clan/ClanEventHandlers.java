package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import com.narutotoaddon.clanexpansion.mission.MissionManager;
import com.narutotoaddon.clanexpansion.mission.Missions;
import com.narutotoaddon.clanexpansion.network.ClanSync;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Reage aos eventos do sistema de clas: grava historico (persistido), concede conquistas,
 * avisa jogadores e sincroniza o cliente.
 */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID)
public final class ClanEventHandlers {
    private ClanEventHandlers() {}

    private static String clanKey(Clan c) {
        return "!clan.narutoto_clanexpansion." + c.id;
    }

    private static String missionKey(String id) {
        return "!mission.narutoto_clanexpansion." + id + ".name";
    }

    @SubscribeEvent
    public static void onJoin(ClanEvents.JoinEvent e) {
        ServerPlayer p = e.player;
        ClanCapability.get(p).addHistory(ClanService.day(p.server), false, "join", clanKey(e.clan));
        Achievements.award(p, Achievements.JOIN);
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.join", e.clan.displayName())
                .withStyle(ChatFormatting.GREEN));
    }

    @SubscribeEvent
    public static void onGrade(ClanEvents.GradeChangeEvent e) {
        ServerPlayer p = e.player;
        ClanCapability.get(p).addHistory(ClanService.day(p.server), false,
                e.isPromotion() ? "grade_up" : "grade_down", "!grade.narutoto_clanexpansion." + e.to.id);
        p.sendSystemMessage(Component.translatable(
                e.isPromotion() ? "msg.narutoto_clanexpansion.promoted" : "msg.narutoto_clanexpansion.demoted",
                e.to.display()).withStyle(e.isPromotion() ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (e.to.atLeast(ClanGrade.JOUNIN)) Achievements.award(p, Achievements.JOUNIN);
    }

    @SubscribeEvent
    public static void onLeader(ClanEvents.LeaderChangeEvent e) {
        MinecraftServer server = e.server;
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(e.clan);
        String newName = e.newName.isEmpty() ? "!npc.narutoto_clanexpansion.leader_npc" : e.newName;
        s.addHistory(ClanService.day(server), "leader_change", newName);
        data.setDirty();

        if (s.revoltActive && e.oldLeader != null) {
            MissionManager.failRevolt(server, e.clan, "lider_trocado");
        }
        if (e.oldLeader != null) {
            ServerPlayer old = server.getPlayerList().getPlayer(e.oldLeader);
            if (old != null) {
                ClanCapability.get(old).addHistory(ClanService.day(server), false, "leader_lost", clanKey(e.clan));
                old.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.leader_lost", e.clan.displayName())
                        .withStyle(ChatFormatting.RED));
                ClanSync.send(old);
            }
        }
        if (e.newLeader != null) {
            ServerPlayer nl = server.getPlayerList().getPlayer(e.newLeader);
            if (nl != null) {
                ClanPlayerData d = ClanCapability.get(nl);
                d.elder = false;
                d.addHistory(ClanService.day(server), false, "leader_become", clanKey(e.clan));
                Achievements.award(nl, Achievements.LEADER);
                ClanSync.send(nl);
            }
        }
        ClanService.broadcastToClan(server, e.clan, Component.translatable("msg.narutoto_clanexpansion.leader_changed",
                e.clan.displayName(), e.newName.isEmpty() ? Component.translatable("npc.narutoto_clanexpansion.leader_npc") : Component.literal(e.newName))
                .withStyle(ChatFormatting.GOLD));
        ClanSync.sendToClan(server, e.clan);
    }

    @SubscribeEvent
    public static void onMission(ClanEvents.MissionEvent e) {
        ServerPlayer p = e.player;
        ClanPlayerData d = ClanCapability.get(p);
        long day = ClanService.day(p.server);
        String key = missionKey(e.missionId);
        switch (e.kind) {
            case ACCEPTED -> {
                d.addHistory(day, false, "mission_accepted", key);
                if (!Missions.EXTERMINIO.equals(e.missionId) && !Missions.REVOLTA.equals(e.missionId)) {
                    p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_accepted",
                            Component.translatable("mission.narutoto_clanexpansion." + e.missionId + ".name"))
                            .withStyle(ChatFormatting.GREEN));
                }
            }
            case DECLINED -> {
                d.addHistory(day, false, "mission_declined", key);
                p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_declined",
                        Component.translatable("mission.narutoto_clanexpansion." + e.missionId + ".name"))
                        .withStyle(ChatFormatting.GRAY));
            }
            case COMPLETED -> {
                boolean special = Missions.EXTERMINIO.equals(e.missionId) || Missions.REVOLTA.equals(e.missionId);
                // missoes especiais ficam registradas permanentemente no historico
                d.addHistory(day, special, "mission_completed", key);
                p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_completed",
                        Component.translatable("mission.narutoto_clanexpansion." + e.missionId + ".name"))
                        .withStyle(ChatFormatting.GOLD));
                if (!special) Achievements.award(p, Achievements.MISSIONS);
                if (Missions.REVOLTA.equals(e.missionId) && ClanService.isLeader(p, e.clan)) {
                    Achievements.award(p, Achievements.REVOLT);
                }
            }
            case FAILED -> {
                d.addHistory(day, false, "mission_failed", key);
                p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.mission_failed",
                        Component.translatable("mission.narutoto_clanexpansion." + e.missionId + ".name"))
                        .withStyle(ChatFormatting.RED));
            }
        }
        ClanSync.send(p);
    }

    @SubscribeEvent
    public static void onReputation(ClanEvents.ReputationEvent e) {
        ServerPlayer p = e.player;
        int delta = e.newValue - e.oldValue;
        if (ClanService.repTier(e.oldValue) != ClanService.repTier(e.newValue)) {
            ClanCapability.get(p).addHistory(ClanService.day(p.server), false, "reputation_tier",
                    "!rep.narutoto_clanexpansion." + ClanService.repTier(e.newValue));
            p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.rep_tier",
                    ClanService.repTitle(e.newValue)).withStyle(delta > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        } else {
            p.displayClientMessage(Component.translatable("msg.narutoto_clanexpansion.rep_change",
                    (delta > 0 ? "+" : "") + delta, e.newValue).withStyle(delta > 0 ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void onHostility(ClanEvents.HostilityEvent e) {
        ClanWorldData data = ClanWorldData.get(e.server);
        data.state(e.clan).addHistory(ClanService.day(e.server), e.hostile ? "hostile_on" : "hostile_off");
        data.setDirty();
        ClanService.broadcastToClan(e.server, e.clan, Component.translatable(
                e.hostile ? "msg.narutoto_clanexpansion.hostile_on" : "msg.narutoto_clanexpansion.hostile_off",
                e.clan.displayName()).withStyle(e.hostile ? ChatFormatting.DARK_RED : ChatFormatting.GREEN));
    }

    @SubscribeEvent
    public static void onTraitor(ClanEvents.TraitorEvent e) {
        ServerPlayer p = e.player;
        // conclusao registrada permanentemente no historico do jogador
        ClanCapability.get(p).addHistory(ClanService.day(p.server), true, "traitor", clanKey(e.clan));
        Achievements.award(p, Achievements.TRAITOR);
        ClanWorldData data = ClanWorldData.get(p.server);
        data.state(e.clan).addHistory(ClanService.day(p.server), "traitor", p.getGameProfile().getName());
        data.setDirty();
        p.sendSystemMessage(Component.translatable("msg.narutoto_clanexpansion.traitor_self", e.clan.displayName())
                .withStyle(ChatFormatting.DARK_RED));
        ClanService.broadcastToClan(p.server, e.clan, Component.translatable("msg.narutoto_clanexpansion.traitor_announce",
                p.getDisplayName(), e.clan.displayName()).withStyle(ChatFormatting.DARK_RED));
        ClanSync.send(p);
    }
}
