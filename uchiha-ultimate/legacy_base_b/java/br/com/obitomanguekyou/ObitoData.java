package br.com.obitomanguekyou;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Estado "Obito desbloqueado" do jogador e concessao dos jutsus do Obito.
 *
 * Quem tem o Mangekyou do Obito (olho do Obito instalado no Extracao de Olhos, dono "obito" gravado pelo Narutoto
 * ou sorteio do primeiro despertar) fica com os poderes dele PARA SEMPRE, mesmo retirando o olho depois. Como nos
 * demais Mangekyous, os jutsus so funcionam com o Mangekyou Sharingan ativo (forma 2 ou maior).
 */
public final class ObitoData {
    private ObitoData() {}

    /** Poderes do Obito liberados (permanente). */
    public static final String TAG_UNLOCKED = "obito_manguekyou_unlocked";
    /** O sorteio do primeiro despertar ja foi feito por este addon (o Obito so tem 1 chance, nunca rola de novo). */
    public static final String TAG_ROLLED = "obito_manguekyou_rolled";

    /** Jutsus do Obito no Narutoto. O "Kamui Transferencia (Total)" e so a outra posicao da troca do (Parcial). */
    private static final String[] KAMUI_KEYS = {"jutsu.kamui_intangible", "jutsu.kamui_transfer_part"};
    private static final int BAR_SLOTS = 20; // jutsu_key1..jutsu_key20 (PlayerVariables do Narutoto 0.4.1)

    public static boolean isUnlocked(Entity e) {
        return e.getPersistentData().getBoolean(TAG_UNLOCKED);
    }

    /** Mangekyou (ou Eterno / Rinnegan) ativo no Narutoto. */
    public static boolean mangekyouActive(Entity e) {
        return Narutoto.getDouble(e, "if_sharigan", -1.0D) >= 2.0D;
    }

    public static void unlock(ServerPlayer p, boolean announce) {
        if (isUnlocked(p)) return;
        p.getPersistentData().putBoolean(TAG_UNLOCKED, true);
        if (announce) p.sendSystemMessage(Component.translatable("msg.obito_manguekyou.unlocked"));
    }

    /** Chamado uma vez por segundo, no servidor. */
    public static void tick(ServerPlayer p) {
        if (!isUnlocked(p)) {
            boolean viaEye = ExtraBridge.hasObitoEye(p);
            boolean viaOwner = mangekyouActive(p) && "obito".equalsIgnoreCase(Narutoto.getString(p, "mangekyo_owner", ""));
            if (viaEye || viaOwner) unlock(p, true);
        }
        if (isUnlocked(p) && mangekyouActive(p)) grantJutsus(p);
    }

    /**
     * Coloca os jutsus do Obito no Narutoto: grava no learned_jutsu e no primeiro slot livre da barra. So adiciona o
     * que ainda nao foi aprendido (por este addon ou pelo caminho normal do Narutoto); nunca remove nada.
     */
    public static void grantJutsus(ServerPlayer p) {
        String learned = Narutoto.getString(p, "learned_jutsu", null);
        if (learned == null) return; // variaveis do Narutoto indisponiveis
        boolean changed = false;
        for (String key : KAMUI_KEYS) {
            String name = Component.translatable(key).getString();
            if (learned.contains(key) || learned.contains(name)) continue;
            learned = learned + name + key;
            changed = true;
            boolean onBar = false;
            for (int n = 1; n <= BAR_SLOTS && !onBar; n++) {
                if (name.equals(Narutoto.getString(p, "jutsu_key" + n, "x"))) onBar = true;
            }
            for (int n = 1; n <= BAR_SLOTS && !onBar; n++) {
                String slot = "jutsu_key" + n;
                if (Narutoto.getString(p, slot, "x").isEmpty() && Narutoto.setString(p, slot, name)) onBar = true;
            }
        }
        if (!changed) return;
        if (!Narutoto.setString(p, "learned_jutsu", learned)) return;
        Narutoto.sync(p);
        if (p.getServer() != null) {
            p.getServer().execute(() -> {
                Narutoto.callProcedure("JutsuSwichNameDisplayProcedure", p);
                Narutoto.sync(p);
            });
        }
        sound(p, "learn_jutsu", SoundEvents.PLAYER_LEVELUP, 1.2F);
        p.sendSystemMessage(Component.translatable("msg.obito_manguekyou.kamui_granted"));
    }

    static void sound(ServerPlayer p, String narutotoSound, SoundEvent fallback, float pitch) {
        SoundEvent s = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("narutoto", narutotoSound));
        p.level().playSound(null, p.blockPosition(), s != null ? s : fallback, SoundSource.PLAYERS, 1.0F, pitch);
    }
}
