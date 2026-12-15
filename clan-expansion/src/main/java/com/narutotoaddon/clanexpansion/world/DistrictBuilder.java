
package com.narutotoaddon.clanexpansion.world;

import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.npc.NpcRole;
import com.narutotoaddon.clanexpansion.npc.NpcSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Constroi proceduralmente um bairro de cla (30x30) a partir da origem do registro.
 * Nenhuma coordenada e fixa: a origem vem de DistrictManager, ao lado de uma Konoha existente.
 */
public final class DistrictBuilder {
    private DistrictBuilder() {}

    private record Palette(Block wall, Block roof, Block floor, Block accent, Block post, Block door) {}

    private static Palette palette(Clan clan) {
        return switch (clan) {
            case UCHIHA -> new Palette(Blocks.DEEPSLATE_BRICKS, Blocks.RED_TERRACOTTA, Blocks.SPRUCE_PLANKS, Blocks.RED_WOOL,
                    Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_DOOR);
            case UZUMAKI -> new Palette(Blocks.WHITE_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.BIRCH_PLANKS, Blocks.RED_CONCRETE,
                    Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_DOOR);
            case HYUGA -> new Palette(Blocks.QUARTZ_BRICKS, Blocks.BLUE_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.WHITE_WOOL,
                    Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_DOOR);
            case NARA -> new Palette(Blocks.OAK_PLANKS, Blocks.GREEN_TERRACOTTA, Blocks.SPRUCE_PLANKS, Blocks.GREEN_WOOL,
                    Blocks.STRIPPED_OAK_LOG, Blocks.OAK_DOOR);
        };
    }

    private static void set(ServerLevel level, DistrictRecord r, int lx, int ly, int lz, BlockState state) {
        level.setBlock(r.local(lx, ly, lz), state, 2);
    }

    private static void set(ServerLevel level, DistrictRecord r, int lx, int ly, int lz, Block block) {
        set(level, r, lx, ly, lz, block.defaultBlockState());
    }

    private static void fill(ServerLevel level, DistrictRecord r, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) set(level, r, x, y, z, block);
            }
        }
    }

    private static boolean replaceable(BlockState st) {
        return st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty()
                || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS);
    }

    public static void build(ServerLevel level, DistrictRecord r) {
        Palette pal = palette(r.clan);
        boolean needLabels = !hasLabels(level, r);
        terraform(level, r);
        roads(level, r);

        // portao de entrada
        for (int y = 1; y <= 6; y++) {
            set(level, r, 13, y, 0, pal.post());
            set(level, r, 17, y, 0, pal.post());
        }
        fill(level, r, 12, 7, 0, 18, 7, 0, pal.accent());
        set(level, r, 13, 7, 0, pal.wall());
        set(level, r, 17, 7, 0, pal.wall());
        if (needLabels) {
            label(level, r, 15, 8.0, 0, Component.translatable("district.narutoto_clanexpansion.title", r.clan.displayName()));
        }

        // lampioes ao longo da rua principal
        for (int z : new int[]{4, 10, 16}) {
            for (int x : new int[]{13, 17}) {
                set(level, r, x, 1, z, Blocks.OAK_FENCE);
                set(level, r, x, 2, z, Blocks.OAK_FENCE);
                set(level, r, x, 3, z, Blocks.LANTERN);
            }
        }

        // casas de moradores (portas voltadas para a rua)
        house(level, r, pal, 1, 2, 6, 6, 4, 1);
        house(level, r, pal, 1, 10, 6, 6, 4, 1);
        house(level, r, pal, 23, 2, 6, 6, 4, 2);
        house(level, r, pal, 23, 10, 6, 6, 4, 2);

        // residencia do anciao, salao de missoes e residencia do lider
        house(level, r, pal, 1, 19, 8, 7, 5, 0);
        house(level, r, pal, 22, 19, 7, 7, 5, 0);
        house(level, r, pal, 10, 19, 11, 10, 6, 0);

        // interior do lider: estantes e atril; salao de missoes: atril
        for (int x = 11; x <= 19; x += 2) set(level, r, x, 1, 27, Blocks.BOOKSHELF);
        set(level, r, 15, 1, 22, Blocks.LECTERN);
        set(level, r, 25, 1, 24, Blocks.LECTERN);
        set(level, r, 24, 1, 21, Blocks.BARREL);
        set(level, r, 3, 1, 24, Blocks.BOOKSHELF);

        // campo de treinamento
        fill(level, r, 8, 0, 3, 12, 0, 12, Blocks.COARSE_DIRT);
        for (int z : new int[]{5, 8, 11}) {
            set(level, r, 10, 1, z, Blocks.HAY_BLOCK);
            set(level, r, 10, 2, z, Blocks.TARGET);
        }

        // poco
        fill(level, r, 19, 0, 5, 21, 0, 7, Blocks.STONE_BRICKS);
        fill(level, r, 19, 1, 5, 21, 1, 7, Blocks.STONE_BRICK_WALL);
        set(level, r, 20, 1, 6, Blocks.WATER);

        // placas de identificacao (nomes flutuantes), sem duplicar se ja existirem
        if (needLabels) buildLabels(level, r);
        spawnInitial(level, r);
    }

    private static void buildLabels(ServerLevel level, DistrictRecord r) {
        label(level, r, 15, 1.0 + 7, 18.5, Component.translatable("district.narutoto_clanexpansion.leader_house"));
        label(level, r, 5, 1.0 + 6, 18.5, Component.translatable("district.narutoto_clanexpansion.elder_house"));
        label(level, r, 25, 1.0 + 6, 18.5, Component.translatable("district.narutoto_clanexpansion.mission_hall"));
        label(level, r, 10, 4.0, 13.5, Component.translatable("district.narutoto_clanexpansion.dojo"));
    }

    private static void terraform(ServerLevel level, DistrictRecord r) {
        for (int lx = -1; lx <= DistrictRecord.SIZE; lx++) {
            for (int lz = -1; lz <= DistrictRecord.SIZE; lz++) {
                for (int ly = 1; ly <= 14; ly++) {
                    BlockPos p = r.local(lx, ly, lz);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
                level.setBlock(r.local(lx, 0, lz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int ly = -1; ly >= -8; ly--) {
                    BlockPos p = r.local(lx, ly, lz);
                    if (replaceable(level.getBlockState(p))) {
                        level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
                    } else {
                        break;
                    }
                }
            }
        }
    }

    private static void roads(ServerLevel level, DistrictRecord r) {
        for (int z = 0; z <= 18; z++) {
            for (int x = 14; x <= 16; x++) set(level, r, x, 0, z, Blocks.DIRT_PATH);
        }
        for (int x = 1; x <= 28; x++) {
            set(level, r, x, 0, 17, Blocks.DIRT_PATH);
            set(level, r, x, 0, 18, Blocks.DIRT_PATH);
        }
    }

    /**
     * Casa retangular. doorSide: 0 = parede de menor z (voltada para a rua), 1 = parede de maior x, 2 = parede de menor x.
     */
    private static void house(ServerLevel level, DistrictRecord r, Palette pal, int x0, int z0, int w, int d, int h, int doorSide) {
        int x1 = x0 + w - 1;
        int z1 = z0 + d - 1;

        // piso
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) set(level, r, x, 0, z, pal.floor());
        }

        // paredes (colunas de canto em tronco) e interior vazio
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                for (int y = 1; y <= h; y++) {
                    if (corner) set(level, r, x, y, z, pal.post());
                    else if (edge) set(level, r, x, y, z, pal.wall());
                    else set(level, r, x, y, z, Blocks.AIR);
                }
            }
        }

        // janelas
        int mx = x0 + w / 2;
        int mz = z0 + d / 2;
        if (doorSide != 0) set(level, r, mx, 2, z0, Blocks.GLASS);
        set(level, r, mx, 2, z1, Blocks.GLASS);
        if (doorSide != 2) set(level, r, x0, 2, mz, Blocks.GLASS);
        if (doorSide != 1) set(level, r, x1, 2, mz, Blocks.GLASS);

        // telhado em degraus
        for (int k = 0; k < 5; k++) {
            int ax0 = x0 - 1 + k;
            int ax1 = x1 + 1 - k;
            int az0 = z0 - 1 + k;
            int az1 = z1 + 1 - k;
            if (ax0 > ax1 || az0 > az1) break;

            for (int x = ax0; x <= ax1; x++) {
                for (int z = az0; z <= az1; z++) set(level, r, x, h + 1 + k, z, pal.roof());
            }
        }

        // iluminacao e mobilia
        set(level, r, x0 + 1, 1, z0 + 1, Blocks.TORCH);
        set(level, r, x1 - 1, 1, z1 - 1, Blocks.TORCH);
        set(level, r, x1 - 1, 1, z0 + 1, Blocks.CRAFTING_TABLE);

        // porta
        int dx;
        int dz;
        Direction facing;

        switch (doorSide) {
            case 1 -> {
                dx = x1;
                dz = z0 + d / 2;
                facing = Direction.EAST;
            }
            case 2 -> {
                dx = x0;
                dz = z0 + d / 2;
                facing = Direction.WEST;
            }
            default -> {
                dx = x0 + w / 2;
                dz = z0;
                facing = Direction.NORTH;
            }
        }

        BlockState lower = pal.door().defaultBlockState()
                .setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);

        set(level, r, dx, 1, dz, lower);
        set(level, r, dx, 2, dz, upper);

        // tapete de entrada na cor do cla
        if (doorSide == 0) set(level, r, dx, 0, dz - 1, pal.accent());
        else if (doorSide == 1) set(level, r, dx + 1, 0, dz, pal.accent());
        else set(level, r, dx - 1, 0, dz, pal.accent());
    }

    private static boolean hasLabels(ServerLevel level, DistrictRecord r) {
        return !level.getEntitiesOfClass(
                ArmorStand.class,
                r.bounds(),
                a -> a.getTags().contains("narutoto_clanexpansion_label")
        ).isEmpty();
    }

    private static void label(ServerLevel level, DistrictRecord r, int lx, double ly, double lz, Component name) {
        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        if (stand == null) return;

        // Configura o Armor Stand como pequeno usando dados NBT.
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Small", true);
        stand.load(tag);

        BlockPos base = r.local(lx, 0, 0);
        stand.moveTo(base.getX() + 0.5, r.groundY + ly, r.originZ + lz, 0.0F, 0.0F);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.setInvulnerable(true);
        stand.setCustomName(name);
        stand.setCustomNameVisible(true);
        stand.addTag("narutoto_clanexpansion_label");

        level.addFreshEntity(stand);
    }

    // ------------------------------------------------------------------ populacao inicial

    public static BlockPos streetPoint(ServerLevel level, DistrictRecord r) {
        for (int i = 0; i < 12; i++) {
            int x = 7 + level.getRandom().nextInt(16);
            int z = 1 + level.getRandom().nextInt(16);
            if (x >= 18 && x <= 22 && z >= 4 && z <= 8) continue;
            return r.local(x, 1, z);
        }
        return r.local(15, 1, 8);
    }

    private static void spawnInitial(ServerLevel level, DistrictRecord r) {
        // idempotente: se ja ha NPCs do cla no bairro, a populacao inicial nao e repetida
        if (!level.getEntitiesOfClass(
                com.narutotoaddon.clanexpansion.npc.ClanNpcEntity.class,
                r.bounds().inflate(12.0),
                n -> n.getClan() == r.clan
        ).isEmpty()) return;

        BlockPos home = r.center();
        NpcSpawner.spawn(level, r.clan, NpcRole.LEADER, r.local(15, 1, 24), home);
        NpcSpawner.spawn(level, r.clan, NpcRole.ELDER, r.local(4, 1, 22), home);
        NpcSpawner.spawn(level, r.clan, NpcRole.MISSION_GIVER, r.local(25, 1, 22), home);
        NpcSpawner.spawn(level, r.clan, NpcRole.TRAINER, r.local(11, 1, 8), home);

        for (int i = 0; i < 4; i++) NpcSpawner.spawn(level, r.clan, NpcRole.JOUNIN, streetPoint(level, r), home);
        for (int i = 0; i < 6; i++) NpcSpawner.spawn(level, r.clan, NpcRole.CHUNIN, streetPoint(level, r), home);
        for (int i = 0; i < 8; i++) NpcSpawner.spawn(level, r.clan, NpcRole.GENIN, streetPoint(level, r), home);
        for (int i = 0; i < 4; i++) NpcSpawner.spawn(level, r.clan, NpcRole.CIVILIAN, streetPoint(level, r), home);
    }
}
