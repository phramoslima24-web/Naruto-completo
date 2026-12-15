package com.uchihaultimate.api;

import com.uchihaultimate.UchihaUltimate;
import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.EyeService;
import com.uchihaultimate.core.EyeStore;
import com.uchihaultimate.eyes.ClientEyeCache;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeSources;
import com.uchihaultimate.eyes.EyeType;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/**
 * API PUBLICA E ESTAVEL do Uchiha Ultimate para os proximos addons (Obito Ultimate, Amaterasu Ultimate, Narutoto Ultimate).
 *
 * Regras de estabilidade:
 *  - So existem classes do pacote {@code com.uchihaultimate.api} (+ {@code api.event}); nada fora dele e contrato.
 *  - So Strings/ints/booleans: sem enums/classes internas. Ids novos podem aparecer; os atuais nunca mudam.
 *  - O Uchiha Ultimate NUNCA depende de um addon dependente: dependencia e sempre {@code addon -> Uchiha Ultimate}.
 *  - Leitura e livre; escrita so pelas operacoes abaixo (todas validadas no servidor).
 *
 * Como usar (resumo; veja docs/API.md): declare {@code uchiha_ultimate} como dependencia no mods.toml, consulte
 * {@link #getEyes(Player)} e inscreva-se nos eventos de {@code api.event.UchihaEyeEvent}.
 */
public final class UchihaUltimateAPI {
    private UchihaUltimateAPI() {}

    /** Versao do CONTRATO da API (incrementa so em mudancas incompativeis). */
    public static final int API_VERSION = 1;

    public static final String MOD_ID = UchihaUltimate.MODID;

    /** O Uchiha Ultimate esta instalado? (para integracoes OPCIONAIS; addons com dependencia obrigatoria nao precisam). */
    public static boolean isLoaded() {
        try {
            return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Estado dos olhos do jogador. SERVIDOR: le o estado persistente (autoritativo). CLIENTE: le a copia sincronizada
     * (o jogador local e os que ele enxerga). Retorna uma visao vazia (olhos comuns) se nao houver dados.
     */
    public static EyeView getEyes(Player player) {
        if (player instanceof ServerPlayer) return new EyeView(EyeStore.load(player));
        EyeData cached = ClientEyeCache.get(player.getUUID());
        return new EyeView(cached == null ? new EyeData() : cached);
    }

    // ---- atalhos de consulta frequentes

    public static boolean hasMangekyou(Player player, String owner) { return getEyes(player).hasMangekyou(owner); }
    public static boolean hasEternalEye(Player player) { return getEyes(player).hasEternalEye(); }
    public static boolean hasRinnegan(Player player) { return getEyes(player).hasRinnegan(); }
    public static boolean hasRinneSharingan(Player player) { return getEyes(player).isRinneSharinganUnlocked(); }
    public static boolean isEternalUnlocked(Player player) { return getEyes(player).isEternalUnlocked(); }
    public static boolean everHadMangekyou(Player player, String owner) { return getEyes(player).everHadMangekyou(owner); }

    // ---- escrita (SO servidor)

    /**
     * Registra uma fonte de olhos extraiveis (cadaver de uma entidade). Chamar no FMLCommonSetupEvent do addon.
     * @param entityId   id da entidade (ex.: "obito_ultimate:obito_npc")
     * @param eyeType    "sharingan", "mangekyo", "eternal", "byakugan" ou "rinnegan"
     * @param owner      dono do olho ("obito" ...) ou ""
     * @param left/right quais olhos existem no cadaver
     */
    public static void registerEyeSource(String entityId, String eyeType, String owner, boolean left, boolean right) {
        EyeType type = EyeType.byId(eyeType);
        if (!type.isDojutsu()) throw new IllegalArgumentException("Tipo de olho invalido: " + eyeType);
        EyeSources.register(entityId, type, owner == null ? "" : owner, left, right);
    }

    /**
     * Define um olho diretamente (uso administrativo / cutscenes de outros addons). Passa por TODAS as regras
     * (historico, Eterno, Rinne...) e e persistido e sincronizado.
     */
    public static void setEye(ServerPlayer player, int side, String eyeType, @Nullable String owner) {
        setEye(player, side, eyeType, owner, null);
    }

    /**
     * Igual a {@link #setEye(ServerPlayer, int, String, String)}, com a ORIGEM do olho (ver {@code EyeOrigin}:
     * "", "player:uuid:nome" ou "npc:entidade"; qualquer outro formato e descartado). Um {@code eyeType} desconhecido
     * NAO muda nada (antes virava olho comum e apagava o olho atual).
     */
    public static void setEye(ServerPlayer player, int side, String eyeType, @Nullable String owner, @Nullable String origin) {
        EyeType type = parseType(eyeType);
        if (type == null) return;
        EyeService.forceSet(player, side == EyeView.RIGHT ? com.uchihaultimate.eyes.EyeSide.RIGHT : com.uchihaultimate.eyes.EyeSide.LEFT,
                new Eye(type, owner == null ? "" : owner, com.uchihaultimate.eyes.EyeOrigin.clean(origin)));
    }

    /**
     * Esse olho poderia ser instalado agora neste lado? (mesmas regras do transplante; nao altera nada).
     * Retorna "ok", "not_an_eye", "invalid_owner" ou "same_eye".
     */
    public static String checkInstall(Player player, int side, String eyeType, @Nullable String owner) {
        EyeType type = parseType(eyeType);
        if (type == null) return "not_an_eye";
        EyeData data = player instanceof ServerPlayer ? EyeStore.load(player) : null;
        if (data == null) {
            EyeData cached = ClientEyeCache.get(player.getUUID());
            data = cached == null ? new EyeData() : cached;
        }
        return com.uchihaultimate.core.EyeTransplants.check(data,
                side == EyeView.RIGHT ? com.uchihaultimate.eyes.EyeSide.RIGHT : com.uchihaultimate.eyes.EyeSide.LEFT,
                new Eye(type, owner == null ? "" : owner)).name().toLowerCase(java.util.Locale.ROOT);
    }

    @Nullable
    private static EyeType parseType(String id) {
        for (EyeType t : EyeType.values()) if (t.id.equals(id)) return t;
        return null;
    }
}
