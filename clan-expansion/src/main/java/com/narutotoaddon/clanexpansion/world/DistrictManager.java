package com.narutotoaddon.clanexpansion.world;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import com.narutotoaddon.clanexpansion.clan.Clan;
import com.narutotoaddon.clanexpansion.clan.ClanWorldData;
import com.narutotoaddon.clanexpansion.npc.ClanNpcEntity;
import com.narutotoaddon.clanexpansion.npc.NpcRole;
import com.narutotoaddon.clanexpansion.npc.NpcSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Localiza estruturas de Konoha ja existentes (narutoto:konoha_village), planeja um conjunto de
 * quatro bairros ao lado delas (sem coordenadas fixas), constroi com calma ao longo dos ticks e
 * mantem a populacao dos bairros.
 */
@Mod.EventBusSubscriber(modid = ClanExpansionMod.MODID)
public final class DistrictManager {
    private static final ResourceLocation KONOHA_ID = new ResourceLocation("narutoto", "konoha_village");
    private static final int GAP = 16;
    private static final int COMPOUND = DistrictRecord.SIZE * 2 + 4;

    private static final Deque<DistrictRecord> QUEUE = new ArrayDeque<>();
    private static boolean queueLoaded;

    private DistrictManager() {}

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        QUEUE.clear();
        queueLoaded = false;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) return;
        if (!(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        ClanWorldData data = ClanWorldData.get(level.getServer());
        if (!queueLoaded) {
            queueLoaded = true;
            QUEUE.clear();
            QUEUE.addAll(data.pending);
        }
        long t = level.getGameTime();
        if (t % 100 == 0) scanVillages(level, data);
        if (t % 4 == 0) processQueue(level, data);
        if (t % 200 == 100) maintainPopulation(level, data);
    }

    // ------------------------------------------------------------------ deteccao de Konoha

    /** Falhas e proxima tentativa por vila (chave = chunk inicial da estrutura). Em memoria; o resultado final e persistido. */
    private static final Map<Long, Integer> FAILS = new HashMap<>();
    private static final Map<Long, Long> NEXT_TRY = new HashMap<>();

    private static void scanVillages(ServerLevel level, ClanWorldData data) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure konoha = registry.get(KONOHA_ID);
        if (konoha == null) return;
        long now = level.getGameTime();
        for (ServerPlayer player : level.players()) {
            ChunkPos pc = player.chunkPosition();
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    int cx = pc.x + dx;
                    int cz = pc.z + dz;
                    if (!level.hasChunk(cx, cz)) continue;
                    List<StructureStart> starts = level.structureManager().startsForStructure(new ChunkPos(cx, cz), s -> s == konoha);
                    for (StructureStart start : starts) {
                        if (!start.isValid()) continue;
                        long key = start.getChunkPos().toLong();
                        if (data.villagesDone.contains(key)) continue;
                        Long next = NEXT_TRY.get(key);
                        if (next != null && now < next) continue;
                        int fails = FAILS.getOrDefault(key, 0);
                        if (planCompound(level, data, start, fails >= 3)) {
                            data.villagesDone.add(key);
                            data.setDirty();
                            FAILS.remove(key);
                            NEXT_TRY.remove(key);
                        } else {
                            FAILS.put(key, fails + 1);
                            NEXT_TRY.put(key, now + 1200L);
                        }
                    }
                }
            }
        }
    }

    /** Alturas em 9 pontos do retangulo: {y do chao (mediana), variacao, pontos com agua}. */
    private static int[] terrainStats(ServerLevel level, int minX, int minZ) {
        int[] hs = new int[9];
        int water = 0;
        int i = 0;
        for (int gx = 0; gx < 3; gx++) {
            for (int gz = 0; gz < 3; gz++) {
                int x = minX + gx * (COMPOUND - 1) / 2;
                int z = minZ + gz * (COMPOUND - 1) / 2;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
                if (top - floor > 1) water++;
                hs[i++] = floor;
            }
        }
        Arrays.sort(hs);
        return new int[]{hs[hs.length / 2] - 1, hs[hs.length - 1] - hs[0], water};
    }

    private static boolean rectsOverlap(int ax, int az, int aw, int bx, int bz, int bw, int margin) {
        return ax - margin < bx + bw && ax + aw + margin > bx && az - margin < bz + bw && az + aw + margin > bz;
    }

    /** O retangulo nao pode tocar bairros ja existentes/planejados nem outras estruturas geradas. */
    private static boolean blocked(ServerLevel level, ClanWorldData data, int minX, int minZ) {
        for (DistrictRecord r : data.districts) {
            if (rectsOverlap(minX, minZ, COMPOUND, r.originX, r.originZ, DistrictRecord.SIZE, 6)) return true;
        }
        for (DistrictRecord r : data.pending) {
            if (rectsOverlap(minX, minZ, COMPOUND, r.originX, r.originZ, DistrictRecord.SIZE, 6)) return true;
        }
        int x0 = minX - 8;
        int z0 = minZ - 8;
        int x1 = minX + COMPOUND + 8;
        int z1 = minZ + COMPOUND + 8;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (StructureStart st : level.structureManager().startsForStructure(new ChunkPos(cx, cz), s -> true)) {
                    if (st.isValid() && st.getBoundingBox().intersects(x0, z0, x1, z1)) return true;
                }
            }
        }
        return false;
    }

    /**
     * Escolhe um lado livre de Konoha e agenda os quatro bairros. Retorna false se ainda nao e possivel
     * (chunks nao carregados ou terreno inadequado). Em modo relaxado (apos varias falhas) aceita terreno mais irregular/agua.
     */
    private static boolean planCompound(ServerLevel level, ClanWorldData data, StructureStart start, boolean relaxed) {
        BoundingBox bb = start.getBoundingBox();
        int cx = (bb.minX() + bb.maxX()) / 2;
        int cz = (bb.minZ() + bb.maxZ()) / 2;
        int[] best = null;
        int bestY = 0;
        int bestScore = Integer.MAX_VALUE;
        for (int gap : new int[]{GAP, GAP * 3}) {
            int[][] candidates = {
                    {bb.maxX() + gap, cz - COMPOUND / 2},
                    {bb.minX() - gap - COMPOUND, cz - COMPOUND / 2},
                    {cx - COMPOUND / 2, bb.maxZ() + gap},
                    {cx - COMPOUND / 2, bb.minZ() - gap - COMPOUND}
            };
            for (int[] c : candidates) {
                BlockPos lo = new BlockPos(c[0] - 2, level.getMinBuildHeight(), c[1] - 2);
                BlockPos hi = new BlockPos(c[0] + COMPOUND + 2, level.getMinBuildHeight(), c[1] + COMPOUND + 2);
                if (!level.hasChunksAt(lo, hi)) continue;
                int[] stats = terrainStats(level, c[0], c[1]);
                boolean ok = relaxed ? stats[1] <= 30 : (stats[2] == 0 && stats[1] <= 14);
                if (!ok || blocked(level, data, c[0], c[1])) continue;
                int score = stats[1] + stats[2] * 10;
                if (score < bestScore) {
                    bestScore = score;
                    best = c;
                    bestY = stats[0];
                }
            }
            if (best != null) break;
        }
        if (best == null) return false;

        Clan[] order = Clan.values();
        for (int i = 0; i < order.length; i++) {
            int ox = best[0] + (i % 2) * (DistrictRecord.SIZE + 4);
            int oz = best[1] + (i / 2) * (DistrictRecord.SIZE + 4);
            DistrictRecord rec = new DistrictRecord(order[i], ox, oz, bestY);
            data.pending.add(rec);
            QUEUE.add(rec);
        }
        data.setDirty();
        ClanExpansionMod.LOGGER.info("[ClanExpansion] Bairros dos clas planejados junto a Konoha em ({}, {}), y={}{}",
                best[0], best[1], bestY, relaxed ? " (modo relaxado)" : "");
        return true;
    }

    // ------------------------------------------------------------------ construcao

    private static void processQueue(ServerLevel level, ClanWorldData data) {
        DistrictRecord rec = QUEUE.poll();
        if (rec == null) return;
        boolean alreadyBuilt = false;
        for (DistrictRecord r : data.districts) {
            if (r.clan == rec.clan && r.originX == rec.originX && r.originZ == rec.originZ) alreadyBuilt = true;
        }
        if (alreadyBuilt) {
            data.pending.removeIf(p -> p.clan == rec.clan && p.originX == rec.originX && p.originZ == rec.originZ);
            data.setDirty();
            return;
        }
        BlockPos lo = new BlockPos(rec.originX - 2, level.getMinBuildHeight(), rec.originZ - 2);
        BlockPos hi = new BlockPos(rec.originX + DistrictRecord.SIZE + 2, level.getMinBuildHeight(), rec.originZ + DistrictRecord.SIZE + 2);
        if (!level.hasChunksAt(lo, hi)) {
            QUEUE.add(rec); // aguarda um jogador se aproximar
            return;
        }
        // registra como construido ANTES de construir: uma falha nunca causa reconstrucao nem NPCs duplicados
        data.pending.removeIf(p -> p.clan == rec.clan && p.originX == rec.originX && p.originZ == rec.originZ);
        data.districts.add(rec);
        data.setDirty();
        try {
            DistrictBuilder.build(level, rec);
            ClanExpansionMod.LOGGER.info("[ClanExpansion] Bairro {} construido em ({}, {})", rec.clan.id, rec.originX, rec.originZ);
        } catch (Exception ex) {
            ClanExpansionMod.LOGGER.error("[ClanExpansion] Falha ao construir o bairro {}", rec.clan.id, ex);
        }
    }

    // ------------------------------------------------------------------ populacao

    private static final Map<NpcRole, Integer> TARGETS = new EnumMap<>(NpcRole.class);

    static {
        TARGETS.put(NpcRole.LEADER, 1);
        TARGETS.put(NpcRole.ELDER, 1);
        TARGETS.put(NpcRole.MISSION_GIVER, 1);
        TARGETS.put(NpcRole.TRAINER, 1);
        TARGETS.put(NpcRole.JOUNIN, 4);
        TARGETS.put(NpcRole.CHUNIN, 6);
        TARGETS.put(NpcRole.GENIN, 12);
        TARGETS.put(NpcRole.CIVILIAN, 6);
    }

    private static void maintainPopulation(ServerLevel level, ClanWorldData data) {
        for (DistrictRecord rec : data.districts) {
            BlockPos center = rec.center();
            BlockPos lo = new BlockPos(rec.originX - 14, level.getMinBuildHeight(), rec.originZ - 14);
            BlockPos hi = new BlockPos(rec.originX + DistrictRecord.SIZE + 14, level.getMinBuildHeight(), rec.originZ + DistrictRecord.SIZE + 14);
            if (!level.hasChunksAt(lo, hi)) continue;
            boolean near = false;
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(center.getX(), center.getY(), center.getZ()) < 96.0 * 96.0) {
                    near = true;
                    break;
                }
            }
            if (!near) continue;

            ClanWorldData.State state = data.state(rec.clan);
            List<ClanNpcEntity> npcs = level.getEntitiesOfClass(ClanNpcEntity.class, rec.bounds().inflate(12.0),
                    n -> n.isAlive() && n.getClan() == rec.clan);

            // lider NPC vira anciao quando um jogador assume a lideranca
            if (state.leader != null) {
                for (ClanNpcEntity n : npcs) {
                    if (n.getRole() == NpcRole.LEADER) n.setRole(NpcRole.ELDER);
                }
            }
            if (npcs.size() >= 40) continue;
            Map<NpcRole, Integer> counts = new EnumMap<>(NpcRole.class);
            for (ClanNpcEntity n : npcs) counts.merge(n.getRole(), 1, Integer::sum);

            int spawned = 0;
            for (NpcRole role : NpcRole.values()) {
                if (spawned >= 4) break;
                int target = TARGETS.getOrDefault(role, 0);
                if (role == NpcRole.LEADER && state.leader != null) target = 0;
                int have = counts.getOrDefault(role, 0);
                while (have < target && spawned < 4) {
                    BlockPos pos = spawnPoint(level, rec, role);
                    NpcSpawner.spawn(level, rec.clan, role, pos, center);
                    have++;
                    spawned++;
                }
            }
        }
    }

    private static BlockPos spawnPoint(ServerLevel level, DistrictRecord rec, NpcRole role) {
        return switch (role) {
            case LEADER -> rec.local(15, 1, 24);
            case ELDER -> rec.local(4, 1, 22);
            case MISSION_GIVER -> rec.local(25, 1, 22);
            case TRAINER -> rec.local(11, 1, 8);
            default -> DistrictBuilder.streetPoint(level, rec);
        };
    }
}
