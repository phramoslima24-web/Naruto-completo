package com.uchihahyuga.evolution;

import net.minecraft.advancements.Advancement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logica de servidor (autoritativa): transplante, fases dos olhos e Modo Combinado.
 *
 * Fases: 0 = nenhuma, 1 = Byakugan, 2 = Modo Combinado.
 * Todo o estado persistente fica em Player#getPersistentData() sob a chave {@link #KEY}.
 */
public final class EyeEvolution {
    public static final String KEY = "uhe_data";
    public static final int PHASE_NONE = 0;
    public static final int PHASE_BYAKUGAN = 1;
    public static final int PHASE_COMBINED = 2;

    private static final String[] KAMUI_KEYS = {
            "jutsu.kamui_transfer_whole", "jutsu.kamui_transfer_part", "jutsu.kamui_intangible",
            "jutsu.kamuiprison.total", "jutsu.kamuiprison.partial"
    };

    /** Sobreposicao temporaria de if_sharigan: {estagioBase, estagioForcado}. */
    private static final Map<UUID, double[]> OVERRIDE = new ConcurrentHashMap<>();

    private static Item eyeball;

    private EyeEvolution() {}

    // ---------------------------------------------------------------- estado persistente

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(KEY, 10)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    public static boolean isTransplanted(Player p) {
        return data(p).getBoolean("transplanted");
    }

    public static int phase(Player p) {
        return data(p).getInt("phase");
    }

    private static void setPhase(ServerPlayer p, int phase) {
        data(p).putInt("phase", phase);
        Net.broadcastPhase(p, phase);
    }

    // ---------------------------------------------------------------- identificacao

    public static boolean hasAdvancement(ServerPlayer p, String id) {
        MinecraftServer s = p.getServer();
        if (s == null) return false;
        Advancement a = s.getAdvancements().getAdvancement(new ResourceLocation(id));
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Fonte de verdade do NarutoTo para o cla (ver FixRevokeBugProcedure): advancement narutoto:uchiha_clan. */
    public static boolean isUchiha(ServerPlayer p) {
        return hasAdvancement(p, "narutoto:uchiha_clan");
    }

    public static boolean isEyeball(ItemStack st) {
        if (eyeball == null) {
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("narutoto", "byakugan_eyeball"));
            eyeball = it == null ? Items.AIR : it;
        }
        return eyeball != Items.AIR && !st.isEmpty() && st.getItem() == eyeball;
    }

    public static Item eyeballItem() {
        isEyeball(ItemStack.EMPTY);
        return eyeball;
    }

    private static boolean hasImplantTag(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.getString("mkaddon_implant").isEmpty()) return true;
        CompoundTag persisted = root.getCompound("PlayerPersisted");
        return !persisted.getString("mkaddon_implant").isEmpty();
    }

    private static boolean mangekyouUnlocked(ServerPlayer p) {
        return hasAdvancement(p, "narutoto:learn_mangekyo_sasuke")
                || hasImplantTag(p)
                || !Compat.getString(p, "mangekyo_owner", "").isEmpty();
    }

    private static boolean rinneganUnlocked(ServerPlayer p) {
        return hasAdvancement(p, "narutoto:learn_rinnegan") || RinneCompat.serverActive(p);
    }

    // ---------------------------------------------------------------- transplante e drop

    public static void transplant(ServerPlayer p, ItemStack stack) {
        if (isTransplanted(p)) {
            p.displayClientMessage(Component.translatable("msg.uchiha_hyuga_evolution.already_transplanted"), true);
            return;
        }
        stack.shrink(1); // consome o item (servidor), antes de gravar a flag: sem duplicacao
        data(p).putBoolean("transplanted", true);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        playNaruto(p, "inject");
        p.sendSystemMessage(Component.translatable("msg.uchiha_hyuga_evolution.transplant_done"));
    }

    public static void giveEyeball(ServerPlayer killer) {
        Item item = eyeballItem();
        if (item == Items.AIR) return;
        ItemStack out = new ItemStack(item, 1);
        if (!killer.getInventory().add(out)) {
            killer.drop(out, false);
        }
        killer.sendSystemMessage(Component.translatable("msg.uchiha_hyuga_evolution.eyeball_received"));
    }

    // ---------------------------------------------------------------- sequencia

    /** Chamado pelo AdvancePacket (seta para cima apos o Rinne-Sharingan). Tudo e revalidado aqui. */
    public static void advance(ServerPlayer p) {
        int ph = phase(p);
        if (ph >= PHASE_COMBINED) return; // permanece no combinado

        double stage = Compat.getDouble(p, "if_sharigan", 0);
        boolean pre = RinneCompat.present()
                ? (RinneCompat.serverActive(p) && (stage == 3 || stage == 4))
                : stage == 4;
        if (!pre) return;
        if (Compat.getDouble(p, "ninja", 0) <= 0) return;

        if (ph == PHASE_NONE && isUchiha(p) && isTransplanted(p)) {
            setPhase(p, PHASE_BYAKUGAN);
            Compat.setDouble(p, "if_byakugan", 1, true);
            playNaruto(p, "byakugan_open");
            p.displayClientMessage(Component.translatable("msg.uchiha_hyuga_evolution.byakugan_on"), true);
            return;
        }

        if (!mangekyouUnlocked(p) || !rinneganUnlocked(p)) {
            p.displayClientMessage(Component.translatable("msg.uchiha_hyuga_evolution.combined_requirements"), true);
            return;
        }
        setPhase(p, PHASE_COMBINED);
        if (usesByakugan(p, PHASE_COMBINED)) Compat.setDouble(p, "if_byakugan", 1, true);
        playNaruto(p, "rinnegan_open");
        p.displayClientMessage(Component.translatable("msg.uchiha_hyuga_evolution.combined_on"), true);
    }

    private static boolean usesByakugan(ServerPlayer p, int ph) {
        return ph == PHASE_BYAKUGAN || (ph == PHASE_COMBINED && isUchiha(p) && isTransplanted(p));
    }

    /** Encerra o estado nosso (B, seta para baixo, morte, falta de chakra... tudo chega aqui via mudanca de if_sharigan). */
    public static void exit(ServerPlayer p) {
        int old = phase(p);
        if (old == PHASE_NONE) return;
        boolean byak = usesByakugan(p, old);
        setPhase(p, PHASE_NONE);
        if (byak) {
            if (Compat.getDouble(p, "if_byakugan", 0) == 1) Compat.setDouble(p, "if_byakugan", 0, true);
            p.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    // ---------------------------------------------------------------- tick

    /** Inicio do tick (HIGHEST): desfaz a sobreposicao de estagio para que nenhum outro mod a veja. */
    public static void tickStart(ServerPlayer p) {
        restoreOverride(p);
    }

    /** Fim do tick (LOWEST, depois do tick do Rinne-Sharingan e dos demais). */
    public static void tickEnd(ServerPlayer p) {
        int ph = phase(p);
        if (ph == PHASE_NONE) return;

        double stage = Compat.getDouble(p, "if_sharigan", 0);
        boolean valid = RinneCompat.present()
                ? (RinneCompat.serverActive(p) && (stage == 3 || stage == 4))
                : stage == 4;
        if (!valid) {
            exit(p);
            return;
        }
        if (ph == PHASE_BYAKUGAN && !(isUchiha(p) && isTransplanted(p))) {
            exit(p);
            return;
        }
        if (usesByakugan(p, ph) && Compat.getDouble(p, "if_byakugan", 0) != 1) {
            Compat.setDouble(p, "if_byakugan", 1, true);
        }
        if (ph == PHASE_COMBINED && stage == 4) applyKamuiOverride(p);
    }

    /**
     * Kamui (original e Kamui Prison) exige if_sharigan == 2. Quando o jutsu selecionado e de Kamui, o estagio vale 2
     * somente entre o fim deste tick e o inicio do proximo (janela em que chegam os pacotes de tecla).
     */
    private static void applyKamuiOverride(ServerPlayer p) {
        String sel = Compat.getString(p, "jutsu_choosed_name", "");
        if (sel.isEmpty()) return;
        for (String key : KAMUI_KEYS) {
            if (sel.equals(Component.translatable(key).getString())) {
                OVERRIDE.put(p.getUUID(), new double[]{4, 2});
                CompoundTag d = data(p);
                d.putBoolean("override", true);
                d.putDouble("override_base", 4);
                Compat.setDouble(p, "if_sharigan", 2, false);
                return;
            }
        }
    }

    private static void restoreOverride(ServerPlayer p) {
        double[] o = OVERRIDE.remove(p.getUUID());
        if (o == null) return;
        data(p).putBoolean("override", false);
        double cur = Compat.getDouble(p, "if_sharigan", 0);
        if (cur == o[1]) {
            Compat.setDouble(p, "if_sharigan", o[0], false);
        }
        // se cur != forcado, algo externo mudou o estagio (B / seta para baixo): respeita e deixa tickEnd encerrar.
    }

    // ---------------------------------------------------------------- ciclo de vida

    public static void onLogin(ServerPlayer p) {
        CompoundTag d = data(p);
        if (d.getBoolean("override")) { // salvo no meio da janela (queda do servidor etc.)
            d.putBoolean("override", false);
            if (Compat.getDouble(p, "if_sharigan", 0) == 2) {
                Compat.setDouble(p, "if_sharigan", d.getDouble("override_base"), true);
            }
        }
        OVERRIDE.remove(p.getUUID());
        Net.sendPhaseTo(p, p.getUUID(), d.getInt("phase"));
    }

    public static void onLogout(ServerPlayer p) {
        restoreOverride(p); // antes do save do jogador
        OVERRIDE.remove(p.getUUID());
    }

    public static void onClone(ServerPlayer neo, Player original, boolean death) {
        CompoundTag old = original.getPersistentData().getCompound(KEY).copy();
        neo.getPersistentData().put(KEY, old);
        CompoundTag d = data(neo);
        d.putBoolean("override", false);
        OVERRIDE.remove(neo.getUUID());
        if (death) d.putInt("phase", PHASE_NONE); // olhos desligam na morte; o transplante permanece
    }

    public static void resync(ServerPlayer p) {
        Net.broadcastPhase(p, phase(p));
    }

    // ---------------------------------------------------------------- util

    private static void playNaruto(ServerPlayer p, String sound) {
        SoundEvent se = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("narutoto", sound));
        if (se != null) p.level().playSound(null, p.blockPosition(), se, SoundSource.PLAYERS, 2.0F, 1.0F);
    }
}
