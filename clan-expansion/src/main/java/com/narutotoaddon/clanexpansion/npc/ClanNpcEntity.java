package com.narutotoaddon.clanexpansion.npc;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanGrade;
import com.narutotoaddon.clanexpansion.clan.ClanService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * NPC generico de cla. Um unico tipo de entidade serve aos quatro clas; cla, papel e skin
 * ficam em dados sincronizados. Os NPCs existentes do NarutoTo sao reaproveitados apenas
 * por identificacao (ver Clan.ofEntity) e nunca sao substituidos.
 */
public class ClanNpcEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> DATA_CLAN = SynchedEntityData.defineId(ClanNpcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(ClanNpcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(ClanNpcEntity.class, EntityDataSerializers.INT);

    private String npcName = "";
    private int relType;
    private String relName = "";
    private long allyUntil;
    private UUID allyOf;
    private BlockPos home;

    public ClanNpcEntity(EntityType<? extends ClanNpcEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (this.getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_CLAN, 0);
        this.entityData.define(DATA_ROLE, NpcRole.CIVILIAN.ordinal());
        this.entityData.define(DATA_SKIN, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(2, new NpcGoals.FollowLeaderGoal(this));
        this.goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(4, new NpcGoals.SocialGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (LivingEntity le) -> ClanService.isHostileTo(le, getClan())));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                (LivingEntity le) -> isAllyActive() && ClanService.isKonohaNinja(le)));
    }

    // ------------------------------------------------------------------ configuracao

    public void setup(Clan clan, NpcRole role, int skin, String name, BlockPos homePos) {
        this.entityData.set(DATA_CLAN, clan.ordinal());
        this.entityData.set(DATA_ROLE, role.ordinal());
        this.entityData.set(DATA_SKIN, skin);
        this.npcName = name;
        this.home = homePos;
        if (homePos != null) this.restrictTo(homePos, 24);
        applyRoleStats(true);
        refreshName();
    }

    public void setRole(NpcRole role) {
        this.entityData.set(DATA_ROLE, role.ordinal());
        applyRoleStats(true);
        refreshName();
    }

    public void setRelation(int type, String name) {
        this.relType = type;
        this.relName = name == null ? "" : name;
    }

    private void applyRoleStats(boolean heal) {
        NpcRole role = getRole();
        if (getAttribute(Attributes.MAX_HEALTH) != null) getAttribute(Attributes.MAX_HEALTH).setBaseValue(role.health);
        if (getAttribute(Attributes.ATTACK_DAMAGE) != null) getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(role.damage);
        if (heal) this.setHealth(this.getMaxHealth());
    }

    private void refreshName() {
        Clan clan = getClan();
        Component name = Component.translatable("npc.narutoto_clanexpansion.name_format",
                getRole().display(), Component.literal(npcName).withStyle(s -> s.withColor(TextColor.fromRgb(clan.color))));
        this.setCustomName(name);
        this.setCustomNameVisible(true);
    }

    public Clan getClan() {
        Clan[] all = Clan.values();
        int i = this.entityData.get(DATA_CLAN);
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }

    public NpcRole getRole() {
        return NpcRole.byOrdinal(this.entityData.get(DATA_ROLE));
    }

    public int getSkin() {
        return this.entityData.get(DATA_SKIN);
    }

    public ClanGrade getGrade() {
        return getRole().grade;
    }

    public String getNpcName() {
        return npcName;
    }

    public int getRelType() {
        return relType;
    }

    public String getRelName() {
        return relName;
    }

    public BlockPos getHome() {
        return home;
    }

    // ------------------------------------------------------------------ aliados da revolta

    public void setAlly(UUID leader, long untilGameTime) {
        this.allyOf = leader;
        this.allyUntil = untilGameTime;
    }

    public boolean isAllyActive() {
        return allyOf != null && allyUntil > this.level().getGameTime();
    }

    public UUID getAllyOf() {
        return allyOf;
    }

    // ------------------------------------------------------------------ comportamento

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
            NpcInteraction.interact(this, sp);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ceClan", this.entityData.get(DATA_CLAN));
        tag.putInt("ceRole", this.entityData.get(DATA_ROLE));
        tag.putInt("ceSkin", this.entityData.get(DATA_SKIN));
        tag.putString("ceName", npcName);
        tag.putInt("ceRelType", relType);
        tag.putString("ceRelName", relName);
        tag.putLong("ceAllyUntil", allyUntil);
        if (allyOf != null) tag.putUUID("ceAllyOf", allyOf);
        if (home != null) {
            tag.putInt("ceHomeX", home.getX());
            tag.putInt("ceHomeY", home.getY());
            tag.putInt("ceHomeZ", home.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_CLAN, tag.getInt("ceClan"));
        this.entityData.set(DATA_ROLE, tag.getInt("ceRole"));
        this.entityData.set(DATA_SKIN, tag.getInt("ceSkin"));
        this.npcName = tag.getString("ceName");
        this.relType = tag.getInt("ceRelType");
        this.relName = tag.getString("ceRelName");
        this.allyUntil = tag.getLong("ceAllyUntil");
        this.allyOf = tag.hasUUID("ceAllyOf") ? tag.getUUID("ceAllyOf") : null;
        if (tag.contains("ceHomeX")) {
            this.home = new BlockPos(tag.getInt("ceHomeX"), tag.getInt("ceHomeY"), tag.getInt("ceHomeZ"));
            this.restrictTo(this.home, 24);
        }
        applyRoleStats(false);
        refreshName();
    }
}
