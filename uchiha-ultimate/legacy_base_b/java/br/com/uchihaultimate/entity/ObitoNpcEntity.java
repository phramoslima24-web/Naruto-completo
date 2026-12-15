package br.com.uchihaultimate.entity;

import java.util.UUID;
import net.mcreator.narutoto.procedures.FireballJutsuNPCProcedure;
import net.mcreator.narutoto.procedures.KamuiTransferJutsuNPCProcedure;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Obito Uchiha (NPC chefe). Segue a estrutura do PainNPCEntity do Narutoto: PathfinderMob + GeckoLib (modelo e
 * animacoes "npc" do proprio Narutoto), mesmos atributos-base do Pain, ServerBossEvent vermelho com 10 divisoes.
 *
 * Forma renegada: ao chegar a 50% da vida (ou menos) transforma UMA vez, troca a skin e ganha +10% de vida maxima,
 * dano e velocidade. O aumento de vida maxima NAO cura. O estado fica salvo e sincronizado com os clientes.
 *
 * Jutsus: usa os procedimentos ORIGINAIS de NPC do Narutoto (Kamui Transferencia do Kakashi e Bola de Fogo). Nao existe
 * versao de NPC do Estilo Madeira - Mokusatsu Shibari no Narutoto, entao o NPC nao o usa (ele fica com o Obito jogador).
 */
public class ObitoNpcEntity extends PathfinderMob implements GeoEntity {
    public static final EntityDataAccessor<Boolean> RENEGADE = SynchedEntityData.defineId(ObitoNpcEntity.class, EntityDataSerializers.BOOLEAN);

    /** Mesmos valores-base do Pain (800 de vida, armadura 25, dano 20, alcance 32, resistencia a knockback 0.8). */
    private static final double BASE_HEALTH = 800.0D;
    private static final UUID HEALTH_MOD = UUID.fromString("b7a0d5c4-0f1e-4c73-9a52-0b17e0010001");
    private static final UUID DAMAGE_MOD = UUID.fromString("b7a0d5c4-0f1e-4c73-9a52-0b17e0010002");
    private static final UUID SPEED_MOD = UUID.fromString("b7a0d5c4-0f1e-4c73-9a52-0b17e0010003");
    private static final double RENEGADE_BONUS = 0.10D;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossInfo = new ServerBossEvent(this.getDisplayName(), BossBarColor.RED, BossBarOverlay.NOTCHED_10);

    public ObitoNpcEntity(EntityType<? extends ObitoNpcEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setNoAi(false);
        this.setMaxUpStep(0.6F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(RENEGADE, false);
    }

    public boolean isRenegade() {
        return this.entityData.get(RENEGADE);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Mesma pilha de objetivos do Pain
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.4D, true) {
            @Override
            protected double getAttackReachSqr(LivingEntity target) {
                return 0.0D;
            }
        });
        this.goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(4, new FloatGoal(this));
        this.goalSelector.addGoal(5, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(6, new OpenDoorGoal(this, false));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public MobType getMobType() {
        return MobType.UNDEFINED;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypes.IN_FIRE) ? false : super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossInfo.setName(this.getDisplayName());
    }

    // ----------------------------------------------------------------- barra de vida (igual a do Pain)

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossInfo.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossInfo.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossInfo.removeAllPlayers();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossInfo.setProgress(this.getHealth() / this.getMaxHealth());
        if (!this.isRenegade() && this.isAlive() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            transformRenegade();
        }
    }

    // ----------------------------------------------------------------- forma renegada

    private void transformRenegade() {
        float before = this.getHealth();
        addBonus(Attributes.MAX_HEALTH, HEALTH_MOD, "uchiha_ultimate_renegade_health");
        addBonus(Attributes.ATTACK_DAMAGE, DAMAGE_MOD, "uchiha_ultimate_renegade_damage");
        addBonus(Attributes.MOVEMENT_SPEED, SPEED_MOD, "uchiha_ultimate_renegade_speed");
        this.setHealth(before); // a vida maxima maior nao cura
        this.entityData.set(RENEGADE, true);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 1.0D, this.getZ(), 40, 0.5D, 0.8D, 0.5D, 0.05D);
            sl.playSound(null, this.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8F, 1.4F);
        }
    }

    private void addBonus(net.minecraft.world.entity.ai.attributes.Attribute attribute, UUID id, String name) {
        AttributeInstance inst = this.getAttribute(attribute);
        if (inst != null && inst.getModifier(id) == null) {
            inst.addPermanentModifier(new AttributeModifier(id, name, RENEGADE_BONUS, AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Renegade", this.isRenegade()); // os modificadores de atributo ja sao salvos pelo proprio Minecraft
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(RENEGADE, tag.getBoolean("Renegade"));
        this.bossInfo.setName(this.getDisplayName());
    }

    // ----------------------------------------------------------------- jutsus ORIGINAIS do Narutoto

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide || !this.isAlive()) return;
        LivingEntity target = this.getTarget();
        if (target == null || this.distanceToSqr(target) > 18.0D * 18.0D) return;
        // Mesma "janela" do Sharingan do Kakashi: o Kamui de NPC do Narutoto exige sharingan_range > 0
        var data = this.getPersistentData();
        data.putDouble("sharingan_range", 2.0D);
        if (data.getDouble("stop_sametime") != 0.0D || this.getRandom().nextInt(80) != 0) return;
        double x = this.getX(), y = this.getY(), z = this.getZ();
        if (this.getRandom().nextBoolean()) {
            KamuiTransferJutsuNPCProcedure.execute(this.level(), this);
        } else {
            FireballJutsuNPCProcedure.execute(this.level(), x, y, z, this);
        }
    }

    // ----------------------------------------------------------------- atributos e animacao

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.MAX_HEALTH, BASE_HEALTH)
                .add(Attributes.ARMOR, 25.0D)
                .add(Attributes.ATTACK_DAMAGE, 20.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D);
    }

    private PlayState movementPredicate(AnimationState<ObitoNpcEntity> event) {
        boolean moving = event.isMoving() || !(event.getLimbSwingAmount() > -0.15F && event.getLimbSwingAmount() < 0.15F);
        if (moving && !this.isAggressive()) return event.setAndContinue(RawAnimation.begin().thenLoop("walk.animation"));
        if (moving) return event.setAndContinue(RawAnimation.begin().thenLoop("run.animation"));
        return event.setAndContinue(RawAnimation.begin().thenLoop("stand.animation"));
    }

    @Override
    public void registerControllers(ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "movement", 1, this::movementPredicate));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime == 20) {
            this.remove(RemovalReason.KILLED);
            this.dropExperience();
        }
    }
}
