package com.uchihaultimate.mangekyou;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Executa as habilidades dos olhos implantados (lado servidor). O Susanoo e o do proprio mod. */
public final class AbilityHandler {
    private AbilityHandler() {}

    private static String cdKey(Ability a) {
        return "mkaddon_cd_" + a.id;
    }

    public static void use(ServerPlayer p, Ability a) {
        if (a == null || !Implants.owns(p, a)) {
            msg(p, "wrong_implant");
            return;
        }
        if (!Implants.mangekyouActive(p)) {
            msg(p, "need_mangekyou");
            return;
        }
        // Shift + Novo Amaterasu: apaga todos os fogos pretos (sem recarga)
        if (a == Ability.NOVO_AMATERASU && p.isShiftKeyDown()) {
            BlackFire.extinguishAll(p);
            return;
        }
        // olhos cegos: o jutsu precisa de um olho que ainda enxergue (o certo, se for jutsu de olho especifico)
        int blind = Implants.blindMask(p);
        if (blind == 3) {
            msg(p, "both_blind");
            return;
        }
        if (a.eye != Ability.Eye.ANY && (blind & a.eye) != 0) {
            msg(p, "eye_blind");
            return;
        }
        // olhos mistos: o olho de ORIGEM do jutsu precisa enxergar (ex.: Tsukuyomi do Itachi com o olho do Itachi cego)
        if (!Implants.hasSeeingSource(p, a)) {
            msg(p, "eye_blind");
            return;
        }
        long now = p.level().getGameTime();
        long cdEnd = p.getPersistentData().getLong(cdKey(a));
        if (now < cdEnd && !p.getAbilities().instabuild) {
            long secs = (cdEnd - now + 19) / 20;
            p.displayClientMessage(Component.translatable("msg." + MangekyouModule.MODID + ".cooldown", secs), true);
            return;
        }
        // chakra do Narutoto (se nao der para ler a variavel, nao cobra)
        boolean pay = a.chakraCost > 0 && !p.getAbilities().instabuild;
        double chakra = pay ? Bridge.getDouble(p, "chakra", -1) : -1;
        if (pay && chakra >= 0 && chakra < a.chakraCost) {
            p.displayClientMessage(Component.translatable("msg." + MangekyouModule.MODID + ".no_chakra", a.chakraCost), true);
            return;
        }
        boolean ok = switch (a) {
            case NOVO_AMATERASU -> novoAmaterasu(p);
            case KOTOAMATSUKAMI -> kotoamatsukami(p);
            case TSUKUYOMI -> tsukuyomi(p);
            case REWIND -> RewindHandler.rewind(p);
            case TIME_STOP -> TimeStopHandler.start(p);
            case IZANAGI_LEFT, IZANAGI_RIGHT -> IzanagiHandler.arm(p, a.eye);
            case IZANAMI_LEFT, IZANAMI_RIGHT -> IzanamiHandler.cast(p, a);
            case YASAKA_MAGATAMA -> SusanooAbilities.yasakaMagatama(p);
            case SUSANOO_CLONES -> SusanooAbilities.cloneSusanoos(p);
            case YATA_MIRROR -> SusanooAbilities.yataMirror(p);
            case YASAKA_JEWEL -> SusanooAbilities.yasakaJewel(p);
            case TSUKUMO -> SusanooAbilities.tsukumo(p);
            case DRILL_LANCE -> SusanooAbilities.drillLance(p);
            case MUGEN_TSUKUYOMI -> RinneAbilities.mugenTsukuyomi(p);
            case SHINJU_ROOTS -> RinneAbilities.shinjuRoots(p);
            case AMENOMINAKA -> RinneAbilities.amenominaka(p);
            case KAMUI_INTANGIBLE, KAMUI_TRANSFER_WHOLE, KAMUI_TRANSFER_PART -> {
                NativeKamui.use(p, a);
                yield true;
            }
            case MODE_TOBI, MODE_WAR, MODE_JINCHUURIKI -> ObitoHandler.toggleMode(p, a);
            case TRUTH_SEEKING_BALLS -> ObitoHandler.truthSeekingBalls(p);
        };
        if (ok) {
            p.getPersistentData().putLong(cdKey(a), now + a.cooldownTicks);
            if (pay) {
                // le de novo: a habilidade pode ter mexido no chakra (ex.: Tsukuyomi Infinito)
                double now2 = Bridge.getDouble(p, "chakra", -1);
                if (now2 >= 0) {
                    Bridge.setDouble(p, "chakra", Math.max(0, now2 - a.chakraCost));
                    Bridge.sync(p);
                }
            }
        }
    }

    static void msg(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("msg." + MangekyouModule.MODID + "." + key));
    }

    // ---------------------------------------------------------- Novo Amaterasu
    private static boolean novoAmaterasu(ServerPlayer p) {
        ServerLevel lv = (ServerLevel) p.level();
        LivingEntity target = Targeting.livingInSight(p, 48.0D);
        if (target != null) {
            AbilityScheduler.BURNING.put(target.getUUID(),
                    new AbilityScheduler.Timed(lv.dimension(), lv.getGameTime() + 400)); // 20 s seguindo o alvo
            target.setSecondsOnFire(10);
            BlackFire.placeAround(lv, target.blockPosition(), 1);
            lv.playSound(null, target.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
            return true;
        }
        HitResult hr = p.pick(48.0D, 1.0F, false);
        if (hr instanceof BlockHitResult bhr && hr.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bhr.getBlockPos().relative(bhr.getDirection());
            if (BlackFire.placeAround(lv, pos, 2) > 0) {
                lv.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
                return true;
            }
        }
        msg(p, "no_target");
        return false;
    }

    // --------------------------------------------------------- Kotoamatsukami
    private static boolean kotoamatsukami(ServerPlayer p) {
        ServerLevel lv = (ServerLevel) p.level();
        LivingEntity target = Targeting.livingInSight(p, 32.0D);
        if (target == null) {
            msg(p, "no_target");
            return false;
        }
        if (target instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() || pl.isSpectator())) {
            msg(p, "invalid_target");
            return false;
        }
        if (target instanceof ServerPlayer other) {
            other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
            other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            msg(other, "koto_player");
        } else if (target instanceof Mob mob) {
            mob.setTarget(null);
            AbilityScheduler.CONTROLLED.put(mob.getUUID(),
                    new AbilityScheduler.Controlled(lv.dimension(), lv.getGameTime() + 3000, p.getUUID())); // 2,5 min
        } else {
            msg(p, "invalid_target");
            return false;
        }
        lv.playSound(null, target.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.2F);
        lv.sendParticles(ParticleTypes.ENCHANT, target.getX(), target.getY() + 1.5, target.getZ(),
                40, 0.5, 0.5, 0.5, 0.5);
        return true;
    }

    // -------------------------------------------------------------- Tsukuyomi
    private static boolean tsukuyomi(ServerPlayer p) {
        ServerLevel lv = (ServerLevel) p.level();
        LivingEntity target = Targeting.livingInSight(p, 32.0D);
        if (target == null) {
            msg(p, "no_target");
            return false;
        }
        if (target instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() || pl.isSpectator())) {
            msg(p, "invalid_target");
            return false;
        }
        int dur = 200; // 10 s
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, dur, 0));
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, dur, 0));
        target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, dur, 0));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 255));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dur, 4));
        boolean disabledAi = false;
        if (target instanceof Mob mob && !mob.isNoAi()) {
            mob.setNoAi(true);
            disabledAi = true;
        }
        AbilityScheduler.TSUKUYOMI.put(target.getUUID(),
                new AbilityScheduler.Locked(lv.dimension(), lv.getGameTime() + dur, disabledAi));
        lv.playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 1.0F, 0.6F);
        lv.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1.2, target.getZ(), 25, 0.5, 0.8, 0.5, 0.02);
        lv.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY() + 1, target.getZ(),
                30, 0.4, 0.6, 0.4, 0.05);
        return true;
    }
}
