package br.com.obitomanguekyou;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Eventos de servidor do addon. */
public final class ObitoEvents {
    private ObitoEvents() {}

    /** Antes do sorteio do addon Mangekyou (que roda a cada 10 ticks, prioridade normal). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerTickEarly(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient()) return;
        if (!(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        ObitoLottery.check(p);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient()) return;
        if (!(e.player instanceof ServerPlayer p) || p.tickCount < 40 || p.tickCount % 20 != 10) return;
        ObitoData.tick(p);
    }

    /** Os poderes do Obito sobrevivem a morte. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        CompoundTag from = e.getOriginal().getPersistentData();
        CompoundTag to = e.getEntity().getPersistentData();
        if (from.getBoolean(ObitoData.TAG_UNLOCKED)) to.putBoolean(ObitoData.TAG_UNLOCKED, true);
        if (from.getBoolean(ObitoData.TAG_ROLLED)) to.putBoolean(ObitoData.TAG_ROLLED, true);
    }
}
