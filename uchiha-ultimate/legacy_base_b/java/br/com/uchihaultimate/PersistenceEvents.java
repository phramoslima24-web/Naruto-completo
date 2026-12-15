package br.com.uchihaultimate;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Progressao permanente: os olhos instalados e o historico (PlayerEyes) ja sao copiados pelo EyeEvents.onClone. Aqui
 * entram os dados do addon Mangekyou que definem quais Mangekyous o jogador possui (lista de implantes, olho ativo e
 * despertar), para que NADA disso se perca ao morrer. A cegueira e as recargas nao sao copiadas de proposito.
 */
@Mod.EventBusSubscriber(modid = UchihaUltimate.MODID)
public final class PersistenceEvents {
    private PersistenceEvents() {}

    private static final String[] KEYS = {
            "mkaddon_eyes", "mkaddon_implant", "mkaddon_awakened", "mkaddon_sel", "mkaddon_last_stage"
    };

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData();
        CompoundTag now = event.getEntity().getPersistentData();
        for (String key : KEYS) {
            if (old.contains(key) && !now.contains(key)) now.put(key, old.get(key).copy());
        }
    }
}
