package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.bridge.NarutoBridge;
import com.narutotoaddon.clanexpansion.mission.MissionManager;
import com.narutotoaddon.clanexpansion.network.ClanSync;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Regras centrais: graduacao, reputacao, lideranca, hostilidade e traicao. */
public final class ClanService {
    public static final int REP_MIN = -1000;
    public static final int REP_MAX = 1000;
    public static final int ELDER_REP = 500;
    public static final int LEADER_REP = 900;

    /** NPCs ja existentes do NarutoTo considerados ninjas de Konoha. */
    private static final Set<String> KONOHA_NINJAS = Set.of(
            "konoha_genin", "konoha_chunin", "konoha_jonin", "konoha_anbu",
            "kakashi_npc", "iruka_npc", "might_guy_npc", "ten_ten_npc", "neji_npc",
            "tsunade_npc", "jiraiya_npc", "minato_npc");

    private ClanService() {}

    public static long day(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    public static Clan clanOf(Player p) {
        return NarutoBridge.detectClan(p);
    }

    public static boolean isTraitorOf(Player p, Clan clan) {
        if (clan == null) return false;
        ClanPlayerData d = ClanCapability.get(p);
        return d.traitor && clan.id.equals(d.traitorClan);
    }

    /** Beneficios e servicos exclusivos: so para membros que nao traíram o proprio cla. */
    public static boolean hasBenefits(Player p, Clan clan) {
        return clan != null && !isTraitorOf(p, clan);
    }

    public static boolean isLeader(ServerPlayer p, Clan clan) {
        if (clan == null) return false;
        UUID leader = ClanWorldData.get(p.server).state(clan).leader;
        return leader != null && leader.equals(p.getUUID());
    }

    public static ClanGrade gradeOf(ServerPlayer p, Clan clan) {
        if (clan == null) return ClanGrade.MEMBRO;
        if (isLeader(p, clan)) return ClanGrade.LIDER;
        int rank = NarutoBridge.ninjaRank(p);
        if (rank >= 3) {
            return ClanCapability.get(p).elder ? ClanGrade.ANCIAO : ClanGrade.JOUNIN;
        }
        if (rank == 2) return ClanGrade.CHUNIN;
        if (rank == 1) return ClanGrade.GENIN;
        return ClanGrade.MEMBRO;
    }

    public static boolean isJounin(ServerPlayer p) {
        return NarutoBridge.ninjaRank(p) >= 3;
    }

    // ------------------------------------------------------------------ reputacao

    public static int repTier(int rep) {
        if (rep <= -300) return 0;
        if (rep < 0) return 1;
        if (rep < 100) return 2;
        if (rep < 400) return 3;
        if (rep < 800) return 4;
        return 5;
    }

    public static Component repTitle(int rep) {
        return Component.translatable("rep.narutoto_clanexpansion." + repTier(rep));
    }

    public static void addReputation(ServerPlayer p, int delta, String reason) {
        ClanPlayerData d = ClanCapability.get(p);
        Clan clan = d.clan();
        if (clan == null || delta == 0) return;
        int old = d.reputation;
        int now = Math.max(REP_MIN, Math.min(REP_MAX, old + delta));
        if (now == old) return;
        d.reputation = now;
        ClanEvents.post(new ClanEvents.ReputationEvent(p, clan, old, now, reason));
        ClanSync.send(p);
    }

    // ------------------------------------------------------------------ lideranca / hostilidade

    /** Define o lider oficial do cla (null devolve o cargo ao lider NPC). */
    public static void setLeader(MinecraftServer server, Clan clan, ServerPlayer newLeader, String reason) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        UUID newId = newLeader == null ? null : newLeader.getUUID();
        if (Objects.equals(s.leader, newId)) return;
        UUID oldId = s.leader;
        String oldName = s.leaderName;
        s.leader = newId;
        s.leaderName = newLeader == null ? "" : newLeader.getGameProfile().getName();
        data.setDirty();
        ClanEvents.post(new ClanEvents.LeaderChangeEvent(server, clan, oldId, oldName, newId, s.leaderName, reason));
    }

    public static void adjustStanding(MinecraftServer server, Clan clan, int delta) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        s.konohaStanding = Math.max(REP_MIN, Math.min(REP_MAX, s.konohaStanding + delta));
        data.setDirty();
    }

    public static void setHostile(MinecraftServer server, Clan clan, boolean hostile) {
        ClanWorldData data = ClanWorldData.get(server);
        ClanWorldData.State s = data.state(clan);
        if (s.hostile == hostile) return;
        s.hostile = hostile;
        data.setDirty();
        ClanEvents.post(new ClanEvents.HostilityEvent(server, clan, hostile));
        ClanSync.sendToClan(server, clan);
    }

    // ------------------------------------------------------------------ traicao

    public static void onTraitor(ServerPlayer p, Clan clan) {
        ClanPlayerData d = ClanCapability.get(p);
        d.traitor = true;
        d.traitorClan = clan.id;
        d.exterminationDone = true;
        d.elder = false;
        d.activeMission = "";
        d.progress = 0;
        if (isLeader(p, clan)) setLeader(p.server, clan, null, "traicao");
        addReputation(p, -3000, "traicao");
        ClanEvents.post(new ClanEvents.TraitorEvent(p, clan));
        ClanSync.send(p);
    }

    // ------------------------------------------------------------------ identificacao

    /**
     * Ninja de Konoha: NPCs do NarutoTo listados acima ou qualquer entidade marcada com a tag
     * "ce_konoha_ninja" (ponto de integracao para outros addons).
     */
    public static boolean isKonohaNinja(Entity e) {
        if (e.getTags().contains(Clan.TAG_KONOHA_NINJA)) return true;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return key != null && key.getNamespace().equals("narutoto") && KONOHA_NINJAS.contains(key.getPath());
    }

    /** Verdadeiro se o alvo e um jogador traidor deste cla. */
    public static boolean isHostileTo(LivingEntity living, Clan clan) {
        return living instanceof Player p && isTraitorOf(p, clan);
    }

    /** Verdadeiro se o alvo e membro de um cla declarado hostil a Konoha. */
    public static boolean isKonohaHostile(LivingEntity living) {
        if (!(living instanceof ServerPlayer p)) return false;
        Clan c = ClanCapability.get(p).clan();
        return c != null && !isTraitorOf(p, c) && ClanWorldData.get(p.server).state(c).hostile;
    }

    // ------------------------------------------------------------------ tick por jogador

    public static void tickPlayer(ServerPlayer p) {
        // sem as variaveis do NarutoTo (login/respawn/clone em andamento) nada e alterado: evita "sair do cla" por leitura nula
        if (!NarutoBridge.hasVars(p)) return;
        ClanPlayerData d = ClanCapability.get(p);
        Clan before = d.clan();
        Clan now = clanOf(p);

        if (now != before) {
            if (before != null) {
                if (!d.activeMission.isEmpty()) MissionManager.fail(p, "mudanca_cla");
                d.elder = false;
                if (isLeader(p, before)) setLeader(p.server, before, null, "saiu");
            }
            d.clanId = now == null ? "" : now.id;
            d.lastGrade = -1;
            if (now != null) {
                d.reputation = 0;
                ClanEvents.post(new ClanEvents.JoinEvent(p, now));
            }
            ClanSync.send(p);
        }

        // quem nao e mais do cla nao pode ser lider dele
        ClanWorldData data = ClanWorldData.get(p.server);
        for (Clan c : Clan.values()) {
            if (c != now && p.getUUID().equals(data.state(c).leader)) setLeader(p.server, c, null, "saiu");
        }

        if (now == null) return;

        if (d.elder && d.reputation < -200) d.elder = false;
        if (isLeader(p, now) && d.reputation < -500) setLeader(p.server, now, null, "reputacao");

        ClanGrade g = gradeOf(p, now);
        if (d.lastGrade != g.level()) {
            ClanGrade from = d.lastGrade < 0 ? null : ClanGrade.byLevel(d.lastGrade);
            d.lastGrade = g.level();
            if (from != null) {
                ClanEvents.post(new ClanEvents.GradeChangeEvent(p, now, from, g));
            }
            if (g.atLeast(ClanGrade.JOUNIN)) Achievements.award(p, Achievements.JOUNIN);
            ClanSync.send(p);
        }
    }

    /** Faz NPCs inimigos (Konoha para clas hostis; cla de origem para traidores) mirarem no jogador. */
    public static void scanHostility(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return;
        ClanPlayerData d = ClanCapability.get(p);
        Clan own = d.clan();
        boolean konohaHostile = own != null && !isTraitorOf(p, own) && ClanWorldData.get(p.server).state(own).hostile;
        Clan traitorOf = d.traitor ? Clan.byId(d.traitorClan) : null;
        if (!konohaHostile && traitorOf == null) return;
        List<Mob> mobs = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20.0), m -> m.isAlive() && m.getTarget() == null);
        for (Mob m : mobs) {
            boolean target = false;
            if (konohaHostile && isKonohaNinja(m)) target = true;
            if (!target && traitorOf != null && Clan.ofEntity(m) == traitorOf) target = true;
            if (target && m.hasLineOfSight(p)) m.setTarget(p);
        }
    }

    // ------------------------------------------------------------------ utilidades de chat

    public static MutableComponent button(String langKey, String command, ChatFormatting color) {
        return Component.translatable(langKey).withStyle(s -> s.withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    public static MutableComponent renderHistory(String entry) {
        String[] parts = entry.split("\\|", -1);
        String day = parts.length > 0 ? parts[0] : "?";
        String key = parts.length > 1 ? parts[1] : "?";
        List<Object> args = new ArrayList<>();
        for (int i = 2; i < parts.length; i++) {
            String a = parts[i];
            args.add(a.startsWith("!") ? Component.translatable(a.substring(1)) : Component.literal(a));
        }
        Component text = Component.translatable("history.narutoto_clanexpansion." + key, args.toArray());
        return Component.translatable("history.narutoto_clanexpansion.line", day, text);
    }

    public static void broadcastToClan(MinecraftServer server, Clan clan, Component msg) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ClanCapability.get(sp).clan() == clan) sp.sendSystemMessage(msg);
        }
    }
}
