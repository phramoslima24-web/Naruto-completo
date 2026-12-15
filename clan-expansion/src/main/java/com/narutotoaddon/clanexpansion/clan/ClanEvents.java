package com.narutotoaddon.clanexpansion.clan;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;

import java.util.UUID;

/** Eventos proprios do sistema de clas (barramento do Forge). Sempre disparados no servidor. */
public final class ClanEvents {
    private ClanEvents() {}

    public static void post(Event event) {
        MinecraftForge.EVENT_BUS.post(event);
    }

    public enum MissionKind { ACCEPTED, DECLINED, COMPLETED, FAILED }

    /** Entrada de um jogador em um cla. */
    public static class JoinEvent extends Event {
        public final ServerPlayer player;
        public final Clan clan;

        public JoinEvent(ServerPlayer player, Clan clan) {
            this.player = player;
            this.clan = clan;
        }
    }

    /** Promocao ou rebaixamento de graduacao. */
    public static class GradeChangeEvent extends Event {
        public final ServerPlayer player;
        public final Clan clan;
        public final ClanGrade from;
        public final ClanGrade to;

        public GradeChangeEvent(ServerPlayer player, Clan clan, ClanGrade from, ClanGrade to) {
            this.player = player;
            this.clan = clan;
            this.from = from;
            this.to = to;
        }

        public boolean isPromotion() {
            return to.level() > from.level();
        }
    }

    /** Nomeacao ou substituicao de lider (newLeader == null significa lider NPC). */
    public static class LeaderChangeEvent extends Event {
        public final MinecraftServer server;
        public final Clan clan;
        public final UUID oldLeader;
        public final String oldName;
        public final UUID newLeader;
        public final String newName;
        public final String reason;

        public LeaderChangeEvent(MinecraftServer server, Clan clan, UUID oldLeader, String oldName,
                                 UUID newLeader, String newName, String reason) {
            this.server = server;
            this.clan = clan;
            this.oldLeader = oldLeader;
            this.oldName = oldName;
            this.newLeader = newLeader;
            this.newName = newName;
            this.reason = reason;
        }
    }

    /** Aceitacao, recusa, conclusao ou fracasso de missao (inclui as missoes especiais). */
    public static class MissionEvent extends Event {
        public final ServerPlayer player;
        public final Clan clan;
        public final String missionId;
        public final MissionKind kind;

        public MissionEvent(ServerPlayer player, Clan clan, String missionId, MissionKind kind) {
            this.player = player;
            this.clan = clan;
            this.missionId = missionId;
            this.kind = kind;
        }
    }

    /** Alteracao de reputacao do jogador com o proprio cla. */
    public static class ReputationEvent extends Event {
        public final ServerPlayer player;
        public final Clan clan;
        public final int oldValue;
        public final int newValue;
        public final String reason;

        public ReputationEvent(ServerPlayer player, Clan clan, int oldValue, int newValue, String reason) {
            this.player = player;
            this.clan = clan;
            this.oldValue = oldValue;
            this.newValue = newValue;
            this.reason = reason;
        }
    }

    /** Cla passa a ser (ou deixa de ser) hostil a Konoha. */
    public static class HostilityEvent extends Event {
        public final MinecraftServer server;
        public final Clan clan;
        public final boolean hostile;

        public HostilityEvent(MinecraftServer server, Clan clan, boolean hostile) {
            this.server = server;
            this.clan = clan;
            this.hostile = hostile;
        }
    }

    /** Reconhecimento de um traidor do proprio cla. */
    public static class TraitorEvent extends Event {
        public final ServerPlayer player;
        public final Clan clan;

        public TraitorEvent(ServerPlayer player, Clan clan) {
            this.player = player;
            this.clan = clan;
        }
    }
}
