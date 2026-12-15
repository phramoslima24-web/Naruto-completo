package br.nwar.mc;

import br.nwar.NinjaWarsMod;
import br.nwar.core.Settings;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Configuração do servidor (nwar-server.toml). Os valores ficam numa única instância de {@link Settings}
 * compartilhada com o {@code Politics}; ela é atualizada no lugar quando o arquivo é carregado ou recarregado.
 */
@Mod.EventBusSubscriber(modid = NinjaWarsMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModConfigs {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue PREPARATION, DURATION, COOLDOWN, GOAL, NPC_CAP,
            PROPOSAL, ALLIANCE_BREAK, REPEAT_KILL, P_PLAYER, P_KAGE, P_GENIN, P_CHUNIN, P_JONIN, P_ANBU,
            MAX_HISTORY, MIN_REWARD;
    public static final ForgeConfigSpec.IntValue MOBILIZE_COOLDOWN, MOBILIZE_MAX;
    private static final Settings SHARED = new Settings();

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("guerra");
        PREPARATION = b.comment("Preparação antes de os pontos valerem (segundos)").defineInRange("preparacao", 120, 0, 86400);
        DURATION = b.comment("Duração máxima (minutos de servidor ligado)").defineInRange("duracao", 120, 1, 100000);
        COOLDOWN = b.comment("Trégua após uma guerra (minutos)").defineInRange("tregua", 30, 0, 100000);
        GOAL = b.comment("Pontos necessários para vencer").defineInRange("meta", 200, 10, 1000000);
        NPC_CAP = b.comment("Máximo de pontos com NPCs por jogador em cada guerra").defineInRange("limiteNpc", 100, 0, 1000000);
        MOBILIZE_COOLDOWN = b.comment("Intervalo entre mobilizações (segundos)").defineInRange("intervaloMobilizacao", 300, 0, 86400);
        MOBILIZE_MAX = b.comment("Máximo de ninjas mobilizados ativos por vila").defineInRange("maximoMobilizados", 8, 0, 64);
        PROPOSAL = b.comment("Validade das propostas de aliança e paz (minutos)").defineInRange("validadeProposta", 10, 1, 100000);
        ALLIANCE_BREAK = b.comment("Intervalo, após romper uma aliança, antes de as vilas poderem guerrear (minutos)")
                .defineInRange("intervaloAposAlianca", 10, 0, 100000);
        REPEAT_KILL = b.comment("Tempo até o mesmo jogador poder pontuar de novo contra a mesma vítima (segundos)")
                .defineInRange("intervaloMesmoAlvo", 300, 0, 86400);
        MIN_REWARD = b.comment("Pontos mínimos de um participante para receber recompensa ao fim da guerra")
                .defineInRange("pontosMinimosRecompensa", 10, 0, 1000000);
        MAX_HISTORY = b.comment("Quantas guerras encerradas ficam guardadas no histórico").defineInRange("historicoMaximo", 100, 1, 10000);
        b.pop();
        b.push("pontos");
        P_PLAYER = b.defineInRange("jogador", 10, 0, 100000);
        P_KAGE = b.defineInRange("kage", 30, 0, 100000);
        P_GENIN = b.defineInRange("genin", 2, 0, 100000);
        P_CHUNIN = b.defineInRange("chunin", 4, 0, 100000);
        P_JONIN = b.defineInRange("jonin", 7, 0, 100000);
        P_ANBU = b.defineInRange("anbu", 10, 0, 100000);
        b.pop();
        SPEC = b.build();
    }

    /** Instância compartilhada; os valores do arquivo são lidos de novo a cada chamada. */
    static Settings settings() {
        refresh();
        return SHARED;
    }

    private static synchronized void refresh() {
        try {
            SHARED.preparationMs = PREPARATION.get() * 1000L;
            SHARED.maxWarMs = DURATION.get() * 60_000L;
            SHARED.warCooldownMs = COOLDOWN.get() * 60_000L;
            SHARED.goal = GOAL.get();
            SHARED.npcPointCap = NPC_CAP.get();
            SHARED.proposalMs = PROPOSAL.get() * 60_000L;
            SHARED.allianceBreakMs = ALLIANCE_BREAK.get() * 60_000L;
            SHARED.repeatKillMs = REPEAT_KILL.get() * 1000L;
            SHARED.minRewardPoints = MIN_REWARD.get();
            SHARED.maxEndedWars = MAX_HISTORY.get();
            SHARED.pointsPlayer = P_PLAYER.get();
            SHARED.pointsKage = P_KAGE.get();
            SHARED.pointsGenin = P_GENIN.get();
            SHARED.pointsChunin = P_CHUNIN.get();
            SHARED.pointsJonin = P_JONIN.get();
            SHARED.pointsAnbu = P_ANBU.get();
        } catch (IllegalStateException notLoadedYet) {
            // o arquivo ainda não foi carregado: valem os padrões de Settings
        }
    }

    @SubscribeEvent
    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) refresh();
    }

    @SubscribeEvent
    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) refresh();
    }

    private ModConfigs() {}
}
