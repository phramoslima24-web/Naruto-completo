package com.narutotoaddon.clanexpansion.npc;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

/** Comportamentos sociais dos NPCs de cla. */
public final class NpcGoals {
    private NpcGoals() {}

    /** Membros proximos do mesmo cla se aproximam, conversam e treinam gestos entre si. */
    public static class SocialGoal extends Goal {
        private final ClanNpcEntity npc;
        private ClanNpcEntity partner;
        private int ticks;

        public SocialGoal(ClanNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (npc.getTarget() != null || npc.getRandom().nextInt(160) != 0) return false;
            List<ClanNpcEntity> near = npc.level().getEntitiesOfClass(ClanNpcEntity.class,
                    npc.getBoundingBox().inflate(7.0),
                    o -> o != npc && o.isAlive() && o.getClan() == npc.getClan());
            if (near.isEmpty()) return false;
            partner = near.get(npc.getRandom().nextInt(near.size()));
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return ticks < 100 && partner != null && partner.isAlive() && npc.getTarget() == null;
        }

        @Override
        public void start() {
            ticks = 0;
        }

        @Override
        public void stop() {
            partner = null;
            npc.getNavigation().stop();
        }

        @Override
        public void tick() {
            ticks++;
            npc.getLookControl().setLookAt(partner, 30.0F, 30.0F);
            if (npc.distanceToSqr(partner) > 6.25) {
                npc.getNavigation().moveTo(partner, 0.7);
            } else {
                npc.getNavigation().stop();
                if (ticks % 25 == 0 && npc.getRole().isNinja()) npc.swing(InteractionHand.MAIN_HAND);
            }
        }
    }

    /** NPCs aliados da revolta acompanham o lider que os convocou. */
    public static class FollowLeaderGoal extends Goal {
        private final ClanNpcEntity npc;
        private Player leader;

        public FollowLeaderGoal(ClanNpcEntity npc) {
            this.npc = npc;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!npc.isAllyActive() || npc.getTarget() != null) return false;
            leader = npc.level().getPlayerByUUID(npc.getAllyOf());
            return leader != null && npc.distanceToSqr(leader) > 64.0;
        }

        @Override
        public boolean canContinueToUse() {
            return npc.isAllyActive() && leader != null && leader.isAlive() && npc.getTarget() == null
                    && npc.distanceToSqr(leader) > 16.0;
        }

        @Override
        public void tick() {
            if (npc.tickCount % 10 == 0) npc.getNavigation().moveTo(leader, 1.1);
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
        }
    }
}
