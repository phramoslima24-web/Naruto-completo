package com.narutotoaddon.clanexpansion.network;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanCapability;
import com.narutotoaddon.clanexpansion.clan.ClanPlayerData;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import com.narutotoaddon.clanexpansion.clan.ClanWorldData;
import com.narutotoaddon.clanexpansion.mission.Missions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Monta e envia o estado de cla de um jogador ao seu cliente. */
public final class ClanSync {
    private ClanSync() {}

    public static CompoundTag build(ServerPlayer p) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        CompoundTag t = new CompoundTag();
        t.putString("clan", d.clanId);
        t.putInt("grade", clan == null ? 0 : ClanService.gradeOf(p, clan).level());
        t.putInt("rep", d.reputation);
        t.putString("mission", d.activeMission);
        t.putInt("progress", d.progress);
        t.putInt("goal", Missions.goalOf(d.activeMission));
        t.putBoolean("traitor", d.traitor);
        if (clan != null) {
            ClanWorldData.State s = ClanWorldData.get(p.server).state(clan);
            t.putBoolean("leader", p.getUUID().equals(s.leader));
            t.putBoolean("hostile", s.hostile);
            t.putBoolean("revolt", s.revoltActive && s.participants.contains(p.getUUID()));
            t.putInt("revProgress", s.revoltProgress);
            t.putInt("revGoal", Missions.REVOLTA_GOAL);
        }
        return t;
    }

    public static void send(ServerPlayer p) {
        if (ModNetwork.CHANNEL == null) return;
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new SyncPacket(build(p)));
    }

    /** Envia o estado atualizado a todos os membros conectados do cla. */
    public static void sendToClan(MinecraftServer server, Clan clan) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ClanCapability.get(sp).clan() == clan) send(sp);
        }
    }
}
