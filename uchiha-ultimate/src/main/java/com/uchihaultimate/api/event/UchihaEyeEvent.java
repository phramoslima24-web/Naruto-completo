package com.uchihaultimate.api.event;

import com.uchihaultimate.api.EyeView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/**
 * Base dos eventos do Uchiha Ultimate. Sao postados no {@code MinecraftForge.EVENT_BUS}, SO NO SERVIDOR, e nao sao
 * cancelaveis (descrevem algo que ja aconteceu). Os outros addons apenas se inscrevem com {@code @SubscribeEvent}.
 */
public abstract class UchihaEyeEvent extends Event {
    private final ServerPlayer player;
    private final EyeView view;

    protected UchihaEyeEvent(ServerPlayer player, EyeView view) {
        this.player = player;
        this.view = view;
    }

    public ServerPlayer getPlayer() { return player; }

    /** Estado dos olhos NO MOMENTO do evento (imutavel). */
    public EyeView getView() { return view; }

    /** Os olhos instalados / cegueira / estado mudaram (instalacao, retirada, evolucao, cura...). */
    public static final class Changed extends UchihaEyeEvent {
        public Changed(ServerPlayer player, EyeView view) { super(player, view); }
    }

    /** O primeiro despertar do Mangekyou acabou de acontecer (sorteio). So dispara UMA vez por jogador. */
    public static final class MangekyouAwakened extends UchihaEyeEvent {
        private final String owner;
        public MangekyouAwakened(ServerPlayer player, EyeView view, String owner) { super(player, view); this.owner = owner; }
        /** Resultado do sorteio: madara, itachi, shisui, sasuke ou obito. */
        public String getOwner() { return owner; }
    }

    /** O Mangekyou Eterno acabou de ser desbloqueado. So dispara UMA vez por jogador. */
    public static final class EternalUnlocked extends UchihaEyeEvent {
        public EternalUnlocked(ServerPlayer player, EyeView view) { super(player, view); }
    }

    /** O Rinne Sharingan acabou de ser liberado. So dispara UMA vez por jogador. */
    public static final class RinneSharinganUnlocked extends UchihaEyeEvent {
        public RinneSharinganUnlocked(ServerPlayer player, EyeView view) { super(player, view); }
    }

    /** A visao foi recuperada depois de Izanagi/Izanami (qualquer Sharingan cura). */
    public static final class SightRestored extends UchihaEyeEvent {
        public SightRestored(ServerPlayer player, EyeView view) { super(player, view); }
    }
}
