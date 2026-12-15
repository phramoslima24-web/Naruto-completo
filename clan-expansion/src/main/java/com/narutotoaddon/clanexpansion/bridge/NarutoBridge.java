package com.narutotoaddon.clanexpansion.bridge;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import com.narutotoaddon.clanexpansion.clan.Clan;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.Capability;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ponte por reflexao para as variaveis existentes do NarutoTo 0.4.1
 * (net.mcreator.narutoto.network.NarutotoModVariables.PlayerVariables).
 * O addon nunca referencia as classes do NarutoTo diretamente.
 */
public final class NarutoBridge {
    private static final String VARS_CLASS = "net.mcreator.narutoto.network.NarutotoModVariables";
    private static boolean initialised;
    private static boolean available;
    private static Capability<?> capability;
    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<>();
    private static volatile Method syncMethod;

    private NarutoBridge() {}

    private static synchronized void init() {
        if (initialised) return;
        initialised = true;
        try {
            Class<?> cls = Class.forName(VARS_CLASS);
            Field f = cls.getField("PLAYER_VARIABLES_CAPABILITY");
            capability = (Capability<?>) f.get(null);
            available = capability != null;
        } catch (Throwable t) {
            available = false;
            ClanExpansionMod.LOGGER.warn("[ClanExpansion] Variaveis do NarutoTo indisponiveis: {}", t.toString());
        }
    }

    public static boolean isAvailable() {
        init();
        return available;
    }

    /** Objeto PlayerVariables do NarutoTo para a entidade, ou null. */
    @SuppressWarnings("unchecked")
    public static Object vars(Entity entity) {
        init();
        if (!available || entity == null) return null;
        try {
            return entity.getCapability((Capability<Object>) capability).resolve().orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Field field(Object vars, String name) {
        Field f = FIELDS.get(name);
        if (f != null) return f;
        try {
            f = vars.getClass().getField(name);
            FIELDS.put(name, f);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean getBool(Object vars, String name) {
        if (vars == null) return false;
        try {
            Field f = field(vars, name);
            return f != null && f.getBoolean(vars);
        } catch (Throwable t) {
            return false;
        }
    }

    public static double getDouble(Object vars, String name) {
        if (vars == null) return 0.0;
        try {
            Field f = field(vars, name);
            return f == null ? 0.0 : f.getDouble(vars);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    public static void setDouble(Entity entity, String name, double value) {
        Object v = vars(entity);
        if (v == null) return;
        try {
            Field f = field(v, name);
            if (f != null) {
                f.setDouble(v, value);
                sync(v, entity);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void sync(Object vars, Entity entity) {
        try {
            if (syncMethod == null) {
                syncMethod = vars.getClass().getMethod("syncPlayerVariables", Entity.class);
            }
            syncMethod.invoke(vars, entity);
        } catch (Throwable ignored) {
        }
    }

    /** Verdadeiro se as variaveis do NarutoTo ja estao disponiveis para o jogador (evita leituras transitórias nulas). */
    public static boolean hasVars(Player player) {
        return vars(player) != null;
    }

    /**
     * Membro do cla segundo o proprio NarutoTo 0.4.1: BecomeXProcedure marca have_clan e concede a conquista
     * "narutoto:<cla>_clan"; IfShowBugProcedure espelha a conquista na flag if_show_<cla>, e FixRevokeBugProcedure
     * zera a flag se a conquista foi revogada. Portanto vale a flag OU a conquista concluida.
     */
    private static boolean isMemberOf(Player player, Object v, Clan clan) {
        if (getBool(v, clan.flag)) return true;
        return player instanceof ServerPlayer sp && hasAdvancement(sp, clan.id + "_clan");
    }

    /** Cla atual (mesma prioridade do ReturnClanProcedure: Uzumaki, Uchiha, Hyuga, Nara) ou null. */
    public static Clan detectClan(Player player) {
        Object v = vars(player);
        if (v == null) return null;
        if (isMemberOf(player, v, Clan.UZUMAKI)) return Clan.UZUMAKI;
        if (isMemberOf(player, v, Clan.UCHIHA)) return Clan.UCHIHA;
        if (isMemberOf(player, v, Clan.HYUGA)) return Clan.HYUGA;
        if (isMemberOf(player, v, Clan.NARA)) return Clan.NARA;
        return null;
    }

    private static boolean hasAdvancement(ServerPlayer p, String id) {
        try {
            Advancement adv = p.server.getAdvancements().getAdvancement(new ResourceLocation("narutoto", id));
            return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Rank ninja do NarutoTo: 0 sem rank, 1 genin, 2 chunin, 3 jounin, 4 kage.
     * Fonte: show_rank (definido por IfShowBugProcedure ao concluir as conquistas genin/chunin/jonin e *kage).
     * ninja_level NAO e usado: 10/20/30 sao apenas os requisitos para PRESTAR o exame com o Iruka.
     */
    public static int ninjaRank(Player player) {
        Object v = vars(player);
        int rank = v == null ? 0 : (int) Math.round(getDouble(v, "show_rank"));
        if (player instanceof ServerPlayer sp) {
            if (hasAdvancement(sp, "hokage") || hasAdvancement(sp, "kazekage") || hasAdvancement(sp, "raikage")
                    || hasAdvancement(sp, "mizukage") || hasAdvancement(sp, "tsuchikage")) {
                rank = Math.max(rank, 4);
            }
            if (hasAdvancement(sp, "jonin")) rank = Math.max(rank, 3);
            if (hasAdvancement(sp, "chunin")) rank = Math.max(rank, 2);
            if (hasAdvancement(sp, "genin")) rank = Math.max(rank, 1);
        }
        return Math.max(0, Math.min(4, rank));
    }

    public static void addMoney(Player player, double amount) {
        Object v = vars(player);
        if (v != null && field(v, "money") != null) {
            setDouble(player, "money", getDouble(v, "money") + amount);
        } else {
            int emeralds = (int) Math.max(1, Math.round(amount / 25.0));
            ItemStack st = new ItemStack(Items.EMERALD, emeralds);
            if (!player.getInventory().add(st)) player.drop(st, false);
        }
    }

    public static void addKonohaFriendship(Player player, double delta) {
        Object v = vars(player);
        if (v == null) return;
        setDouble(player, "konoha_friendship_value", getDouble(v, "konoha_friendship_value") + delta);
    }

    /** Consome chakra; retorna false se nao ha chakra suficiente. Sem variavel de chakra, nao cobra. */
    public static boolean useChakra(Player player, double cost) {
        Object v = vars(player);
        if (v == null || field(v, "chakra") == null) return true;
        double cur = getDouble(v, "chakra");
        if (cur < cost) return false;
        setDouble(player, "chakra", cur - cost);
        return true;
    }
}
