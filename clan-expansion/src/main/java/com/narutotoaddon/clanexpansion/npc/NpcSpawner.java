package com.narutotoaddon.clanexpansion.npc;

import com.narutotoaddon.clanexpansion.ModEntities;
import com.narutotoaddon.clanexpansion.clan.Clan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Criacao de NPCs de cla com nome, skin e relacoes (mentor, equipe, familia). */
public final class NpcSpawner {
    private static final String[] NAMES = {
            "Akira", "Haruto", "Ren", "Daichi", "Kenji", "Sora", "Takeshi", "Ryota", "Hiroshi", "Isamu",
            "Yuki", "Mio", "Rin", "Akane", "Hana", "Sakura", "Emi", "Nao", "Kaede", "Chiyo",
            "Shun", "Tatsuya", "Itsuki", "Noboru", "Kazuki", "Aoi", "Mei", "Natsu", "Satsuki", "Tomoe"
    };

    private NpcSpawner() {}

    public static ClanNpcEntity spawn(ServerLevel level, Clan clan, NpcRole role, BlockPos pos, BlockPos home) {
        ClanNpcEntity e = ModEntities.CLAN_NPC.get().create(level);
        if (e == null) return null;
        RandomSource rnd = level.getRandom();
        int skin;
        if (role == NpcRole.LEADER) skin = 0;
        else if (role == NpcRole.ELDER) skin = 2;
        else if (role.isNinja()) skin = rnd.nextInt(3);
        else skin = 3 + rnd.nextInt(2);
        String name = NAMES[rnd.nextInt(NAMES.length)];
        e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360.0F, 0.0F);
        e.setup(clan, role, skin, name, home);

        List<ClanNpcEntity> peers = level.getEntitiesOfClass(ClanNpcEntity.class, new AABB(pos).inflate(40.0),
                o -> o.isAlive() && o.getClan() == clan);
        List<ClanNpcEntity> seniors = new ArrayList<>();
        for (ClanNpcEntity o : peers) {
            if (o.getRole() == NpcRole.JOUNIN || o.getRole() == NpcRole.CHUNIN || o.getRole() == NpcRole.TRAINER
                    || o.getRole() == NpcRole.MISSION_GIVER || o.getRole() == NpcRole.ELDER) {
                seniors.add(o);
            }
        }
        if (!peers.isEmpty()) {
            switch (role) {
                case GENIN -> {
                    if (!seniors.isEmpty()) e.setRelation(1, seniors.get(rnd.nextInt(seniors.size())).getNpcName());
                }
                case CHUNIN -> e.setRelation(2, peers.get(rnd.nextInt(peers.size())).getNpcName());
                case CIVILIAN -> e.setRelation(3, peers.get(rnd.nextInt(peers.size())).getNpcName());
                default -> { }
            }
        }
        level.addFreshEntity(e);
        return e;
    }
}
