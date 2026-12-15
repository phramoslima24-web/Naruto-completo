package com.uchihaultimate.core;

import com.uchihaultimate.api.EyeView;
import com.uchihaultimate.api.event.UchihaEyeEvent;
import com.uchihaultimate.entity.CorpseEntity;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeItems;
import com.uchihaultimate.eyes.EyeOrigin;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeSources;
import com.uchihaultimate.eyes.EyeType;
import com.uchihaultimate.eyes.NarutoBridge;
import com.uchihaultimate.network.EyeProcedurePacket;
import com.uchihaultimate.network.UUNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

/**
 * LOGICA DE SERVIDOR do sistema central de olhos. Une, sobre o {@link EyeData}:
 *  - extracao em cadaveres, retirada dos proprios olhos e transplante (do addon "Extracao de Olhos");
 *  - ponte com os poderes ORIGINAIS do Narutoto (conquistas, if_sharigan, if_byakugan);
 *  - primeiro despertar aleatorio, Mangekyou Eterno, Rinne Sharingan e cegueira/cura (Izanagi/Izanami).
 * O cliente so envia pedidos; toda validacao acontece aqui.
 */
public final class EyeService {
    private EyeService() {}

    public static final int REMOVE_TICKS = 60;
    private static final String MSG = "message.uchiha_ultimate.";

    /** Duracao da instalacao/substituicao de um olho (a animacao do cliente acompanha este tempo). */
    public static final int INSTALL_TICKS = 40;

    private static final Map<UUID, Removal> REMOVALS = new HashMap<>();
    private static final Map<UUID, Install> INSTALLS = new HashMap<>();

    /** Instalacao em andamento: o item e conferido de novo ao terminar (nada e consumido antes disso). */
    private static final class Install {
        final InteractionHand hand;
        final EyeSide side;
        final Eye eye;
        int ticksLeft;

        Install(InteractionHand hand, EyeSide side, Eye eye, int ticksLeft) {
            this.hand = hand;
            this.side = side;
            this.eye = eye;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final class Removal {
        final EyeSide side;
        int ticksLeft;

        Removal(EyeSide side, int ticksLeft) {
            this.side = side;
            this.ticksLeft = ticksLeft;
        }
    }

    // ================================================================== sincronizacao / eventos

    public static void sync(ServerPlayer player, EyeData data) {
        UUNetwork.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new UUNetwork.EyesSyncPacket(player.getUUID(), data));
    }

    public static void syncTo(ServerPlayer viewer, ServerPlayer target) {
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> viewer),
                new UUNetwork.EyesSyncPacket(target.getUUID(), EyeStore.load(target)));
    }

    /** Persiste, sincroniza e avisa os outros addons (evento {@code Changed}). */
    public static void commit(ServerPlayer player, EyeData data) {
        EyeStore.save(player, data);
        sync(player, data);
        MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.Changed(player, new EyeView(data)));
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** Feedback visual no cliente do proprio jogador (clarao + texto). */
    public static void feedback(ServerPlayer player, int kind, int arg) {
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player), new UUNetwork.EyeFeedbackPacket(kind, arg));
    }

    /** Olho que sai do jogador: se ainda nao tem origem registrada, a origem e o proprio jogador. */
    private static Eye withPlayerOrigin(ServerPlayer player, Eye eye) {
        return eye.hasOrigin() ? eye : eye.withOrigin(EyeOrigin.ofPlayer(player.getUUID(), player.getGameProfile().getName()));
    }

    public static boolean isBusy(ServerPlayer player) {
        return REMOVALS.containsKey(player.getUUID()) || INSTALLS.containsKey(player.getUUID());
    }

    private static Component eyeName(Eye eye) {
        return Component.translatable("eye.uchiha_ultimate." + eye.type.id);
    }

    private static Component sideName(EyeSide side) {
        return Component.translatable("eye_side.uchiha_ultimate." + side.id);
    }

    // ================================================================== extracao em cadaveres

    /** Retorna true se o evento de interacao deve ser consumido (o alvo e um cadaver). */
    public static boolean extractFromCorpse(ServerPlayer player, Entity corpse) {
        if (!(corpse instanceof CorpseEntity c)) return false;
        if (corpse.isRemoved() || player.distanceToSqr(corpse) > 16.0D || !player.isAlive()) return true;
        String entityId = c.getEntityTypeId();
        int mask = c.getExtractedEyes();

        EyeSources.Source source = EyeSources.get(entityId);
        if (source == null) {
            player.displayClientMessage(Component.translatable(MSG + "eye_corpse_none"), true);
            return true;
        }
        EyeSide picked = null;
        for (EyeSide side : EyeSide.values()) {
            int bit = 1 << side.ordinal();
            if (source.has(side) && (mask & bit) == 0) {
                picked = side;
                break;
            }
        }
        if (picked == null) {
            player.displayClientMessage(Component.translatable(MSG + "eye_corpse_done"), true);
            return true;
        }
        // Marca ANTES de entregar o item: a extracao e atomica no servidor e nao pode se repetir.
        mask |= 1 << picked.ordinal();
        c.setExtractedEyes(mask);

        Eye eye = new Eye(source.type(), source.owner(), EyeOrigin.ofEntity(entityId));
        giveOrDrop(player, EyeItems.create(eye));
        player.swing(InteractionHand.MAIN_HAND, true);
        if (corpse.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(new Vector3f(0.65F, 0.02F, 0.02F), 1.2F),
                    corpse.getX(), corpse.getY() + 0.3D, corpse.getZ(), 18, 0.25D, 0.1D, 0.25D, 0.02D);
            level.playSound(null, corpse.getX(), corpse.getY(), corpse.getZ(), SoundEvents.SLIME_SQUISH,
                    SoundSource.PLAYERS, 1.0F, 0.7F);
            level.playSound(null, corpse.getX(), corpse.getY(), corpse.getZ(), SoundEvents.PLAYER_HURT,
                    SoundSource.PLAYERS, 0.4F, 1.4F);
        }
        player.displayClientMessage(Component.translatable(MSG + "eye_extracted", eyeName(eye)), true);
        return true;
    }

    // ================================================================== retirar os proprios olhos

    public static boolean isRemoving(ServerPlayer player) {
        return REMOVALS.containsKey(player.getUUID());
    }

    public static boolean isInstalling(ServerPlayer player) {
        return INSTALLS.containsKey(player.getUUID());
    }

    public static void startRemoval(ServerPlayer player, EyeSide side) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (isBusy(player)) {
            player.displayClientMessage(Component.translatable(MSG + "eye_busy"), true);
            return;
        }
        EyeData data = loadInitialized(player);
        if (data.get(side).type == EyeType.REMOVED) {
            player.displayClientMessage(Component.translatable(MSG + "eye_already_removed", sideName(side)), true);
            return;
        }
        REMOVALS.put(player.getUUID(), new Removal(side, REMOVE_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, REMOVE_TICKS + 10, 2, false, false, true));
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                new EyeProcedurePacket(EyeProcedurePacket.START, side.ordinal(), REMOVE_TICKS));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /** Cancela qualquer procedimento em andamento (retirada OU instalacao), ex.: ao morrer. Nada e consumido. */
    public static void cancelRemoval(ServerPlayer player) {
        Removal removal = REMOVALS.remove(player.getUUID());
        if (removal != null) {
            UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                    new EyeProcedurePacket(EyeProcedurePacket.CANCEL, removal.side.ordinal(), 0));
        }
        Install install = INSTALLS.remove(player.getUUID());
        if (install != null) {
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                    new EyeProcedurePacket(EyeProcedurePacket.CANCEL, install.side.ordinal(), 0));
        }
    }

    /** Chamado a cada tick do servidor para cada jogador. */
    public static void tickRemoval(ServerPlayer player) {
        tickInstall(player);
        Removal removal = REMOVALS.get(player.getUUID());
        if (removal == null) return;
        if (!player.isAlive()) {
            REMOVALS.remove(player.getUUID());
            return;
        }
        removal.ticksLeft--;
        if (removal.ticksLeft % 8 == 0 && player.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(new Vector3f(0.6F, 0.0F, 0.0F), 0.9F),
                    player.getX(), player.getEyeY() - 0.1D, player.getZ(), 4, 0.15D, 0.05D, 0.15D, 0.0D);
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
        if (removal.ticksLeft <= 0) {
            REMOVALS.remove(player.getUUID());
            completeRemoval(player, removal.side);
        }
    }

    private static void completeRemoval(ServerPlayer player, EyeSide side) {
        EyeData data = EyeStore.load(player);
        if (data.get(side).type == EyeType.REMOVED) return; // ja removido: nunca gera item duplicado
        // Estado primeiro (orbita vazia, historico mantido, cegueira do lado limpa), item depois
        Eye eye = withPlayerOrigin(player, EyeTransplants.remove(data, side));
        EyeStore.save(player, data);
        giveOrDrop(player, EyeItems.create(eye));
        enforce(player, data, true, false);
        commit(player, EyeStore.load(player));
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                new EyeProcedurePacket(EyeProcedurePacket.DONE, side.ordinal(), 0));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 0.5F);
        player.displayClientMessage(Component.translatable(MSG + "eye_removed", sideName(side)), true);
    }

    // ================================================================== instalar / substituir

    /**
     * Pedido de instalacao/substituicao (cliente -> servidor). Valida TUDO aqui ({@link EyeTransplants#check}) e inicia o
     * procedimento de {@link #INSTALL_TICKS}; o item so e consumido ao terminar, depois de ser conferido de novo.
     */
    public static void install(ServerPlayer player, InteractionHand hand, EyeSide side) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (isBusy(player)) {
            player.displayClientMessage(Component.translatable(MSG + "eye_busy"), true);
            return;
        }
        Eye incoming = EyeItems.describe(player.getItemInHand(hand));
        if (incoming == null) return;
        EyeData data = loadInitialized(player);
        EyeTransplants.Verdict verdict = EyeTransplants.check(data, side, incoming);
        if (!verdict.ok()) {
            rejectInstall(player, verdict, side);
            return;
        }
        INSTALLS.put(player.getUUID(), new Install(hand, side, incoming, INSTALL_TICKS));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, INSTALL_TICKS + 10, 2, false, false, true));
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                new EyeProcedurePacket(EyeProcedurePacket.INSTALL_START, side.ordinal(), INSTALL_TICKS, incoming.type.ordinal()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    private static void rejectInstall(ServerPlayer player, EyeTransplants.Verdict verdict, EyeSide side) {
        if (verdict == EyeTransplants.Verdict.SAME_EYE) {
            player.displayClientMessage(Component.translatable(MSG + "eye_same", sideName(side)), true);
        } else {
            player.displayClientMessage(Component.translatable(verdict.messageKey()), true);
        }
    }

    private static void failInstall(ServerPlayer player, Install install, Component reason) {
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                new EyeProcedurePacket(EyeProcedurePacket.CANCEL, install.side.ordinal(), 0));
        player.displayClientMessage(reason, true);
    }

    private static void tickInstall(ServerPlayer player) {
        Install install = INSTALLS.get(player.getUUID());
        if (install == null) return;
        if (!player.isAlive() || player.isSpectator()) {
            INSTALLS.remove(player.getUUID());
            return;
        }
        install.ticksLeft--;
        if (install.ticksLeft % 8 == 0 && player.level() instanceof ServerLevel level) {
            level.sendParticles(new DustParticleOptions(new Vector3f(0.6F, 0.05F, 0.05F), 0.9F),
                    player.getX(), player.getEyeY() - 0.1D, player.getZ(), 4, 0.15D, 0.05D, 0.15D, 0.0D);
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.5F, 1.1F);
        }
        if (install.ticksLeft <= 0) {
            INSTALLS.remove(player.getUUID());
            completeInstall(player, install);
        }
    }

    private static void completeInstall(ServerPlayer player, Install install) {
        ItemStack stack = player.getItemInHand(install.hand);
        Eye held = EyeItems.describe(stack);
        if (held == null || !held.sameEye(install.eye)) { // trocou/guardou/gastou o olho durante o procedimento
            failInstall(player, install, Component.translatable(MSG + "eye_lost"));
            return;
        }
        EyeData data = loadInitialized(player);
        EyeTransplants.Verdict verdict = EyeTransplants.check(data, install.side, held); // o estado pode ter mudado
        if (!verdict.ok()) {
            failInstall(player, install, verdict == EyeTransplants.Verdict.SAME_EYE
                    ? Component.translatable(MSG + "eye_same", sideName(install.side))
                    : Component.translatable(verdict.messageKey()));
            return;
        }
        // Consome o item ANTES de devolver o olho antigo (impede duplicacao)
        stack.shrink(1);
        boolean rinneganBefore = data.hasHistory(Owners.H_RINNEGAN);
        EyeTransplants.Outcome out = EyeTransplants.apply(data, install.side, held);
        Eye installed = out.installed();
        boolean cured = out.curedBlindness();
        if (cured) player.removeEffect(MobEffects.BLINDNESS);
        // Sharingan comum pode ativar o primeiro sorteio (nunca sobrescreve um resultado ja registrado)
        if (installed.type == EyeType.SHARINGAN && !data.awakened && (cured || mangekyouStageReached(player))) {
            awaken(player, data);
        }
        normalize(player, data);
        EyeStore.save(player, data);
        if (out.replaced().type != EyeType.REMOVED) giveOrDrop(player, EyeItems.create(withPlayerOrigin(player, out.replaced())));
        enforce(player, data, true, false);
        commit(player, EyeStore.load(player));

        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        UUNetwork.CH.send(PacketDistributor.PLAYER.with(() -> player),
                new EyeProcedurePacket(EyeProcedurePacket.INSTALL_DONE, install.side.ordinal(), 0, installed.type.ordinal()));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 1.2F);
        player.displayClientMessage(Component.translatable(MSG + "eye_installed", eyeName(installed), sideName(install.side)), true);
        feedback(player, UUNetwork.EyeFeedbackPacket.INSTALLED, installed.type.ordinal());
        if (!rinneganBefore && data.hasHistory(Owners.H_RINNEGAN)) feedback(player, UUNetwork.EyeFeedbackPacket.RINNEGAN, 0);
        if (cured) {
            player.sendSystemMessage(Component.translatable("msg.uchiha_ultimate.sight_restored"));
            feedback(player, UUNetwork.EyeFeedbackPacket.SIGHT, 0);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.SightRestored(player, new EyeView(EyeStore.load(player))));
        }
    }

    /** Define um olho diretamente (comando administrativo / API). Passa por todas as regras. */
    public static void forceSet(ServerPlayer player, EyeSide side, Eye eye) {
        EyeData data = loadInitialized(player);
        boolean rinneganBefore = data.hasHistory(Owners.H_RINNEGAN);
        EyeTransplants.Outcome out = EyeTransplants.apply(data, side, eye); // adapta ao Eterno, historico, cegueira, estados invalidos
        normalize(player, data);
        EyeStore.save(player, data);
        enforce(player, data, true, false);
        commit(player, EyeStore.load(player));
        if (out.curedBlindness()) {
            player.removeEffect(MobEffects.BLINDNESS);
            player.sendSystemMessage(Component.translatable("msg.uchiha_ultimate.sight_restored"));
            feedback(player, UUNetwork.EyeFeedbackPacket.SIGHT, 0);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.SightRestored(player, new EyeView(EyeStore.load(player))));
        }
        if (!rinneganBefore && EyeStore.load(player).hasHistory(Owners.H_RINNEGAN) && out.installed().type == EyeType.RINNEGAN) {
            feedback(player, UUNetwork.EyeFeedbackPacket.RINNEGAN, 0);
        }
    }

    // ================================================================== regras centrais (despertar / Eterno / Rinne)

    /** O jogador ja alcancou a forma Mangekyou do Narutoto (estagio >= 2 ou conquista concedida)? */
    private static boolean mangekyouStageReached(ServerPlayer player) {
        Object vars = NarutoBridge.vars(player);
        return NarutoBridge.getDouble(vars, "if_sharigan", 0) >= 2 || isDone(player, ADV_MANGEKYO);
    }

    /** Faz o primeiro sorteio (so se ainda nao houve) e avisa. Retorna o resultado vigente. */
    private static String awaken(ServerPlayer player, EyeData data) {
        boolean first = !data.awakened || data.awakenedOwner.isEmpty();
        String result = EyeRules.ensureAwakened(data, player.getRandom());
        if (first) {
            // grava ANTES de qualquer efeito: o resultado e permanente mesmo se o servidor cair em seguida
            EyeStore.save(player, data);
            player.sendSystemMessage(Component.translatable("msg.uchiha_ultimate.awakened_random",
                    Component.translatable("implant.uchiha_ultimate." + result)));
            feedback(player, UUNetwork.EyeFeedbackPacket.MANGEKYOU, 0);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.MangekyouAwakened(player, new EyeView(data), result));
        }
        return result;
    }

    /**
     * Aplica as regras de evolucao sobre os dados (Eterno e Rinne Sharingan) e avisa o jogador quando algo e
     * desbloqueado. Idempotente. Retorna true se algo mudou.
     */
    static boolean normalize(ServerPlayer player, EyeData data) {
        boolean changed = EyeRules.sanitize(data);
        boolean rinneganBefore = data.hasHistory(Owners.H_RINNEGAN);
        changed |= data.recordEye(data.left) | data.recordEye(data.right);
        if (!rinneganBefore && data.hasHistory(Owners.H_RINNEGAN)) feedback(player, UUNetwork.EyeFeedbackPacket.RINNEGAN, 0);
        boolean eternalBefore = data.eternalUnlocked;
        if (EyeRules.applyEternal(data)) changed = true;
        if (!eternalBefore && data.eternalUnlocked) {
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(new DustParticleOptions(new Vector3f(0.55F, 0.0F, 0.7F), 1.4F),
                        player.getX(), player.getEyeY(), player.getZ(), 40, 0.4D, 0.4D, 0.4D, 0.02D);
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 0.7F);
            }
            player.sendSystemMessage(Component.translatable(MSG + "eternal_awakened"));
            feedback(player, UUNetwork.EyeFeedbackPacket.ETERNAL, 0);
            EyeStore.save(player, data);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.EternalUnlocked(player, new EyeView(data)));
        }
        boolean rinneBefore = data.rinneUnlocked;
        if (EyeRules.applyRinne(data)) changed = true;
        if (!rinneBefore && data.rinneUnlocked) {
            player.sendSystemMessage(Component.translatable(MSG + "rinne_unlocked"));
            feedback(player, UUNetwork.EyeFeedbackPacket.RINNE_SHARINGAN, 0);
            EyeStore.save(player, data);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.RinneSharinganUnlocked(player, new EyeView(data)));
        }
        return changed;
    }

    // ================================================================== cegueira (Izanagi / Izanami)

    /**
     * Cega o olho usado. O Mangekyou Eterno nao cega. Qualquer Sharingan instalado depois devolve a visao
     * ({@link #install}); o olho de origem da cegueira NAO e exigido.
     */
    public static void blind(ServerPlayer player, int eyeBit) {
        EyeData data = EyeStore.load(player);
        if (isEternal(player, data)) {
            player.displayClientMessage(Component.translatable("msg.uchiha_ultimate.eternal_no_blind"), true);
            return;
        }
        // So um olho da familia Sharingan pode ficar cego (o mesmo criterio de EyeRules.sanitize): nada e gravado
        // para depois ser apagado, e a mensagem "ficou cego" so aparece quando houve cegueira de verdade.
        int bit = 0;
        if ((eyeBit & 1) != 0 && EyeData.isSharinganFamily(data.left)) bit |= 1;
        if ((eyeBit & 2) != 0 && EyeData.isSharinganFamily(data.right)) bit |= 2;
        if (bit == 0) return;
        data.blindMask |= bit;
        EyeStore.save(player, data);
        sync(player, data);
        Eye src = data.get((bit & 1) != 0 ? EyeSide.LEFT : EyeSide.RIGHT);
        Component who = Component.translatable("implant.uchiha_ultimate." + (src.owner.isEmpty() ? "itachi" : src.owner));
        player.sendSystemMessage(Component.translatable("msg.uchiha_ultimate." + ((bit & 1) != 0 ? "blinded_left" : "blinded_right"), who));
        if (data.blindMask == 3) player.sendSystemMessage(Component.translatable("msg.uchiha_ultimate.both_blind_warn"));
        MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.Changed(player, new EyeView(data)));
    }

    /** Eterno (olho Eterno instalado, ou forma 3 do Narutoto) nao cega e cura qualquer cegueira. */
    public static boolean isEternal(ServerPlayer player, EyeData data) {
        if (data.left.type == EyeType.ETERNAL || data.right.type == EyeType.ETERNAL) return true;
        return NarutoBridge.getDouble(NarutoBridge.vars(player), "if_sharigan", 0) >= 3;
    }

    // ================================================================== olho ativo

    public static void setActive(ServerPlayer player, String id) {
        EyeData data = EyeStore.load(player);
        boolean valid = ("rinne".equals(id) && data.rinneUnlocked) || data.installedOwners().contains(id);
        if (!valid) return;
        data.activeEye = id;
        EyeStore.save(player, data);
        sync(player, data);
    }

    // ================================================================== ponte com o Narutoto

    private static final String ADV_UCHIHA = "narutoto:uchiha_clan";
    private static final String ADV_HYUGA = "narutoto:hyuga_clan";
    private static final String ADV_BYAKUGAN = "narutoto:learn_byakugan";
    private static final String ADV_SHARINGAN = "narutoto:learn_sharingan";
    private static final String ADV_MANGEKYO = "narutoto:learn_mangekyo_sasuke";
    private static final String ADV_ETERNAL = "narutoto:learn_eternal_sasuke";
    private static final String ADV_RINNEGAN = "narutoto:learn_rinnegan";

    @Nullable
    private static Advancement advancement(ServerPlayer player, String id) {
        return player.server.getAdvancements().getAdvancement(new ResourceLocation(id));
    }

    private static boolean isDone(ServerPlayer player, String id) {
        Advancement adv = advancement(player, id);
        return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
    }

    private static void setAdvancement(ServerPlayer player, String id, boolean wanted) {
        Advancement adv = advancement(player, id);
        if (adv == null) return;
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
        if (wanted && !progress.isDone()) {
            List<String> remaining = new ArrayList<>();
            for (String criterion : progress.getRemainingCriteria()) remaining.add(criterion);
            for (String criterion : remaining) player.getAdvancements().award(adv, criterion);
        } else if (!wanted && progress.hasProgress()) {
            List<String> completed = new ArrayList<>();
            for (String criterion : progress.getCompletedCriteria()) completed.add(criterion);
            for (String criterion : completed) player.getAdvancements().revoke(adv, criterion);
        }
    }

    /** Carrega o estado garantindo a conversao inicial do estado existente do Narutoto (cla / transplante original). */
    public static EyeData loadInitialized(ServerPlayer player) {
        EyeData data = EyeStore.load(player);
        if (!data.initialized) {
            initialize(player, data);
            data = EyeStore.load(player);
        }
        return data;
    }

    /** Le o estado ja existente do Narutoto (cla / transplante original) e converte para olhos. */
    public static void initialize(ServerPlayer player, EyeData data) {
        Object vars = NarutoBridge.vars(player);
        if (vars == null) return;
        boolean advS = isDone(player, ADV_SHARINGAN);
        boolean advB = isDone(player, ADV_BYAKUGAN);
        int level = isDone(player, ADV_RINNEGAN) ? 4 : isDone(player, ADV_ETERNAL) ? 3 : isDone(player, ADV_MANGEKYO) ? 2 : 1;
        String owner = NarutoBridge.getString(vars, "mangekyo_owner").toLowerCase();
        // So "sasuke"/"obito" sao donos que o Narutoto conhece; qualquer outro valor vira "sem dono"
        if (!Owners.isMangekyouOwner(owner)) owner = "";
        Eye sharingan = new Eye(EyeType.sharinganOfLevel(level), level >= 2 && level < 4 ? owner : "");
        Eye byakugan = Eye.of(EyeType.BYAKUGAN);
        boolean tS = NarutoBridge.getBoolean(vars, "sharingan_transplant");
        boolean tB = NarutoBridge.getBoolean(vars, "byakugan_transplant");
        if (advS && advB) {
            data.left = sharingan;
            data.right = byakugan;
        } else if (advS) {
            data.left = sharingan;
            data.right = tS ? Eye.NORMAL : sharingan; // transplante original = um olho so
        } else if (advB) {
            data.left = byakugan;
            data.right = tB ? Eye.NORMAL : byakugan;
        }
        // MIGRACAO da Base B (modulo Hyuuga-Evolucao): Uchiha que ja havia transplantado um Byakugan la agora tem
        // um Sharingan e um Byakugan (o estado antigo "uhe_data" so e LIDO aqui, nunca escrito).
        if (advS && !advB && player.getPersistentData().getCompound("uhe_data").getBoolean("transplanted")) {
            data.left = sharingan;
            data.right = byakugan;
        }
        data.nativeSharingan = advS;
        data.nativeByakugan = advB;
        data.recordEye(data.left);
        data.recordEye(data.right);
        data.initialized = true;
        EyeStore.save(player, data);
        sync(player, data);
    }

    /** Absorve olhos instalados pelo sistema original do Narutoto (itens *_eyeball). */
    private static boolean adoptOriginalTransplants(ServerPlayer player, EyeData data, Object vars) {
        boolean changed = false;
        if (NarutoBridge.getBoolean(vars, "sharingan_transplant") && !data.hasFamily(EyeType.Family.SHARINGAN)
                && isDone(player, ADV_SHARINGAN)) {
            EyeSide slot = freeSlot(data);
            if (slot != null) {
                data.set(slot, Eye.of(EyeType.SHARINGAN));
                NarutoBridge.setBoolean(vars, "sharingan_transplant", false);
                changed = true;
            }
        }
        if (NarutoBridge.getBoolean(vars, "byakugan_transplant") && !data.has(EyeType.BYAKUGAN)
                && isDone(player, ADV_BYAKUGAN)) {
            EyeSide slot = freeSlot(data);
            if (slot != null) {
                data.set(slot, Eye.of(EyeType.BYAKUGAN));
                NarutoBridge.setBoolean(vars, "byakugan_transplant", false);
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Despertar ORIGINAL do Narutoto preservado: quando o Narutoto concede learn_sharingan / learn_byakugan, os olhos
     * comuns viram Sharingan/Byakugan (cla Uchiha/Hyuga: os dois olhos; outro caminho: um olho so).
     */
    private static boolean adoptNativeAwakening(ServerPlayer player, EyeData data) {
        boolean changed = false;
        if (!data.nativeSharingan && !data.grantedSharingan && !data.hasFamily(EyeType.Family.SHARINGAN)
                && isDone(player, ADV_SHARINGAN)) {
            if (fillNormalSlots(data, Eye.of(EyeType.SHARINGAN), isDone(player, ADV_UCHIHA))) {
                data.nativeSharingan = true;
                changed = true;
            }
        }
        if (!data.nativeByakugan && !data.grantedByakugan && !data.has(EyeType.BYAKUGAN)
                && isDone(player, ADV_BYAKUGAN)) {
            if (fillNormalSlots(data, Eye.of(EyeType.BYAKUGAN), isDone(player, ADV_HYUGA))) {
                data.nativeByakugan = true;
                changed = true;
            }
        }
        return changed;
    }

    private static boolean fillNormalSlots(EyeData data, Eye eye, boolean both) {
        boolean any = false;
        for (EyeSide side : EyeSide.values()) {
            if (data.get(side).type == EyeType.NORMAL && (both || !any)) {
                data.set(side, eye);
                any = true;
            }
        }
        return any;
    }

    @Nullable
    private static EyeSide freeSlot(EyeData data) {
        if (data.left.type == EyeType.NORMAL) return EyeSide.LEFT;
        if (data.right.type == EyeType.NORMAL) return EyeSide.RIGHT;
        return null;
    }

    /** Mangekyou que um Sharingan comum vira ao evoluir: sempre o resultado PERMANENTE do primeiro despertar. */
    private static Eye promoted(ServerPlayer player, EyeData data, int level, Eye previous) {
        String owner = awaken(player, data); // sorteia so na primeira vez; depois so devolve o resultado gravado
        EyeType type = level >= 3 ? EyeType.ETERNAL : EyeType.MANGEKYO;
        return new Eye(type, owner, previous.origin); // o MESMO olho evolui: a origem registrada e preservada
    }

    public static void enforce(ServerPlayer player, EyeData data, boolean full) {
        enforce(player, data, full, true);
    }

    /**
     * Mantem os poderes ORIGINAIS do Narutoto coerentes com os olhos: libera/retira as conquistas que habilitam
     * Byakugan/Sharingan e desliga o poder se nao existir nenhum olho que o suporte. Os efeitos em si (visao, jutsus)
     * continuam sendo executados pelo proprio Narutoto.
     *
     * @param allowPromotion false logo apos retirar/instalar um olho: a forma ativa e REBAIXADA ao nivel dos olhos
     *                       restantes (nunca promove o olho que sobrou).
     */
    public static void enforce(ServerPlayer player, EyeData data, boolean full, boolean allowPromotion) {
        Object vars = NarutoBridge.vars(player);
        if (vars == null || !data.initialized) return;

        boolean eyesChanged = adoptOriginalTransplants(player, data, vars);
        eyesChanged |= adoptNativeAwakening(player, data);
        boolean varsChanged = eyesChanged;
        String ownerVar = NarutoBridge.getString(vars, "mangekyo_owner").toLowerCase();

        // (1) Mecanica ORIGINAL do Narutoto preservada: quem desbloqueou o Mangekyou pelo proprio Narutoto
        //     (conquista que NAO foi concedida por este addon) tem os olhos Sharingan elevados a Mangekyou.
        //     O Mangekyou resultante e o do PRIMEIRO DESPERTAR (sorteio unico e permanente).
        if (isDone(player, ADV_MANGEKYO) && !data.grantedMangekyo) {
            for (EyeSide side : EyeSide.values()) {
                Eye eye = data.get(side);
                if (eye.type == EyeType.SHARINGAN) {
                    data.set(side, promoted(player, data, 2, eye));
                    eyesChanged = true;
                }
            }
        }

        // (1b) Rinnegan nativo (conquista do Narutoto, nao concedida pelo addon): os olhos Eternos viram Rinnegan
        if (isDone(player, ADV_RINNEGAN) && !data.grantedRinnegan) {
            for (EyeSide side : EyeSide.values()) {
                if (data.get(side).type == EyeType.ETERNAL) {
                    data.set(side, new Eye(EyeType.RINNEGAN, "", data.get(side).origin)); // preserva a origem
                    eyesChanged = true;
                }
            }
        }

        // (2) Evolucao pela tecla de upgrade do Narutoto (Sharingan -> Mangekyou). O Eterno NUNCA vem da forma
        //     ativa: so existe com olhos Eternos (dois Mangekyous do Itachi).
        int form = (int) NarutoBridge.getDouble(vars, "if_sharigan", 0);
        int maxLevel = data.sharinganLevel();
        int target = Math.min(form, 2);
        if (allowPromotion && maxLevel > 0 && target > maxLevel) {
            for (EyeSide side : EyeSide.values()) {
                Eye eye = data.get(side);
                if (eye.type.family == EyeType.Family.SHARINGAN && eye.type.level == maxLevel) {
                    data.set(side, promoted(player, data, target, eye));
                    eyesChanged = true;
                }
            }
        }
        // historico / Eterno / Rinne (idempotente)
        if (normalize(player, data)) eyesChanged = true;

        // (2b) Eterno DE VERDADE: com olhos Eternos e o Mangekyou ativo (forma 2), a forma sobe para 3 como no
        //      Narutoto original. Sem isso o olho so teria o nome e a textura de Eterno.
        if (allowPromotion && form == 2 && data.sharinganLevel() >= 3) {
            NarutoBridge.setDouble(vars, "if_sharigan", 3);
            NarutoBridge.setDouble(vars, "mangekyo_count", 0);
            form = 3;
            varsChanged = true;
        }
        if (eyesChanged) {
            EyeStore.save(player, data);
            sync(player, data);
            MinecraftForge.EVENT_BUS.post(new UchihaEyeEvent.Changed(player, new EyeView(data))); // API: evolucao/adocao nativa tambem avisa
            full = true;
        }

        boolean hasByakugan = data.has(EyeType.BYAKUGAN);
        int level = data.sharinganLevel();
        boolean forced = false;

        // O transplante original (um olho so) foi absorvido por este sistema: manter as flags desligadas
        if (NarutoBridge.getBoolean(vars, "sharingan_transplant")) {
            NarutoBridge.setBoolean(vars, "sharingan_transplant", false);
            varsChanged = true;
        }
        if (NarutoBridge.getBoolean(vars, "byakugan_transplant")) {
            NarutoBridge.setBoolean(vars, "byakugan_transplant", false);
            varsChanged = true;
        }

        if (!hasByakugan && NarutoBridge.getDouble(vars, "if_byakugan", 0) != 0) {
            NarutoBridge.setDouble(vars, "if_byakugan", 0);
            forced = true;
            varsChanged = true;
        }
        if (form >= 1 && form <= 4) {
            int allowed = level == 0 ? 0 : Math.min(form, level);
            if (allowed != form) {
                NarutoBridge.setDouble(vars, "if_sharigan", allowed);
                forced = true;
                varsChanged = true;
            }
        }
        // Rinnegan puro (sem Sharingan): apertar B abre o Rinnegan direto, sem passar pelas outras formas
        if (NarutoBridge.getDouble(vars, "if_sharigan", 0) == 1 && level == 4 && onlyRinnegan(data)) {
            NarutoBridge.setDouble(vars, "if_sharigan", 4);
            varsChanged = true;
            SoundEvent rinneganOpen = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("narutoto", "rinnegan_open"));
            if (rinneganOpen != null) {
                player.level().playSound(null, player.blockPosition(), rinneganOpen, SoundSource.PLAYERS, 2.0F, 1.0F);
            }
        }
        // "mangekyo_owner" do Narutoto so conhece sasuke / obito (Susanoo+Amaterasu / Kamui nativos). Sem olhos desses
        // donos o dono nativo fica vazio: os poderes nativos de outro personagem nao vazam para quem nao tem o olho.
        // (tambem abaixo do nivel 2: sem Mangekyou instalado nao sobra dono nativo, e o poder nativo nao vaza)
        {
            String wanted = "";
            for (EyeSide side : EyeSide.values()) {
                Eye eye = data.get(side);
                if (eye.type.family == EyeType.Family.SHARINGAN && eye.type.level >= 2) {
                    if (Owners.SASUKE.equals(eye.owner)) wanted = Owners.SASUKE;
                    else if (Owners.OBITO.equals(eye.owner) && !Owners.SASUKE.equals(wanted)) wanted = Owners.OBITO;
                }
            }
            if (!wanted.equals(ownerVar)) {
                NarutoBridge.setString(vars, "mangekyo_owner", wanted);
                varsChanged = true;
            }
        }
        if (varsChanged) NarutoBridge.sync(vars, player);

        if (forced) {
            int formNow = (int) NarutoBridge.getDouble(vars, "if_sharigan", 0);
            boolean anyActive = NarutoBridge.getDouble(vars, "if_byakugan", 0) == 1 || (formNow >= 1 && formNow <= 4);
            if (!anyActive) player.removeEffect(MobEffects.NIGHT_VISION);
        }

        // (3) O Eterno do Narutoto original (icone / botao do painel) NAO desperta mais o Eterno: a conquista e
        //     revogada de imediato se nao houver olhos Eternos.
        if (level < 3 && isDone(player, ADV_ETERNAL)) {
            setAdvancement(player, ADV_ETERNAL, false);
            player.displayClientMessage(Component.translatable(MSG + "eternal_blocked"), false);
        }

        if (full) {
            // Concede o que os olhos exigem; so revoga o que ESTE addon concedeu (despertar nativo nunca e tocado)
            if (hasByakugan) {
                if (!isDone(player, ADV_BYAKUGAN)) {
                    setAdvancement(player, ADV_BYAKUGAN, true);
                    data.grantedByakugan = true;
                    EyeStore.save(player, data);
                }
            } else if (data.grantedByakugan) {
                setAdvancement(player, ADV_BYAKUGAN, false);
                data.grantedByakugan = false;
                EyeStore.save(player, data);
            }
            if (level >= 1) {
                if (!isDone(player, ADV_SHARINGAN)) {
                    setAdvancement(player, ADV_SHARINGAN, true);
                    data.grantedSharingan = true;
                    EyeStore.save(player, data);
                }
            } else if (data.grantedSharingan) {
                setAdvancement(player, ADV_SHARINGAN, false);
                data.grantedSharingan = false;
                EyeStore.save(player, data);
            }
            if (level >= 2) {
                if (!isDone(player, ADV_MANGEKYO)) {
                    setAdvancement(player, ADV_MANGEKYO, true);
                    data.grantedMangekyo = true;
                    EyeStore.save(player, data);
                }
            } else if (data.grantedMangekyo) {
                // so revoga o que ESTE addon concedeu; a progressao nativa do Narutoto nunca e tocada
                setAdvancement(player, ADV_MANGEKYO, false);
                data.grantedMangekyo = false;
                EyeStore.save(player, data);
            }
            if (level >= 3) setAdvancement(player, ADV_ETERNAL, true);
            if (level >= 4) {
                if (!isDone(player, ADV_RINNEGAN)) {
                    setAdvancement(player, ADV_RINNEGAN, true);
                    data.grantedRinnegan = true;
                    EyeStore.save(player, data);
                }
            } else if (data.grantedRinnegan) {
                setAdvancement(player, ADV_RINNEGAN, false);
                data.grantedRinnegan = false;
                EyeStore.save(player, data);
            }
        }
    }

    /** true se TODOS os olhos da familia Sharingan sao Rinnegan (e ha pelo menos um). */
    private static boolean onlyRinnegan(EyeData data) {
        boolean any = false;
        for (EyeSide side : EyeSide.values()) {
            Eye eye = data.get(side);
            if (eye.type.family == EyeType.Family.SHARINGAN) {
                if (eye.type != EyeType.RINNEGAN) return false;
                any = true;
            }
        }
        return any;
    }

    public static void forget(ServerPlayer player) {
        REMOVALS.remove(player.getUUID());
        INSTALLS.remove(player.getUUID());
    }
}
