package br.com.obitomanguekyou;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.fml.ModList;

/**
 * Coloca o Obito no sorteio do primeiro despertar do addon Mangekyou (que sorteia Sasuke, Madara, Itachi ou Shisui
 * e deixa o Obito de fora). Este addon roda ANTES do sorteio dele (prioridade maxima, mesmo tick): com 1 chance em 5
 * o Obito vence e o sorteio original e dispensado; nas outras 4 de 5 o sorteio original segue normalmente e sorteia
 * entre os 4 de sempre (cada um com 1/5 no total, igual ao Obito).
 */
public final class ObitoLottery {
    private ObitoLottery() {}

    public static final String ADDON_MOD_ID = "uchiha_ultimate";
    /** Total de participantes do sorteio: Sasuke, Madara, Itachi, Shisui e Obito. */
    private static final int PARTICIPANTS = 5;

    // chaves do addon Mangekyou (dados persistentes do jogador)
    private static final String MK_AWAKENED = "mkaddon_awakened";
    private static final String MK_EYES = "mkaddon_eyes";
    private static final String MK_ACTIVE = "mkaddon_implant";

    public static void check(ServerPlayer p) {
        if (!ModList.get().isLoaded(ADDON_MOD_ID)) return;
        if (!ObitoData.mangekyouActive(p)) return; // o sorteio do addon acontece quando o Mangekyou fica ativo
        CompoundTag d = p.getPersistentData();
        if (d.getBoolean(MK_AWAKENED) || !d.getString(MK_EYES).isEmpty() || !d.getString(MK_ACTIVE).isEmpty()) return;
        if (d.getBoolean(ObitoData.TAG_ROLLED)) return;
        d.putBoolean(ObitoData.TAG_ROLLED, true); // uma unica rolagem
        if (p.getRandom().nextInt(PARTICIPANTS) != 0) return; // outro vence: o sorteio do addon Mangekyou continua

        // Obito venceu: o sorteio do addon e dispensado e o despertar e do Obito
        d.putBoolean(MK_AWAKENED, true);
        ObitoData.unlock(p, false);
        Narutoto.setString(p, "mangekyo_owner", "obito");
        Narutoto.sync(p);
        ExtraBridge.applyObitoToEyes(p);
        ObitoData.sound(p, "inject", SoundEvents.PLAYER_LEVELUP, 1.0F);
        p.sendSystemMessage(Component.translatable("msg.obito_manguekyou.awakened_random"));
        ObitoData.grantJutsus(p);
    }
}
