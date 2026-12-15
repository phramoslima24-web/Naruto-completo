package com.narutotoaddon.mangekyou;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Coloca e apaga o fogo preto (Amaterasu). Cada chama guarda o dono (BlackFireData). A limpeza e feita pelo
 * SERVIDOR, em lotes por tick, carregando o chunk quando preciso, para funcionar com chamas espalhadas pelo mundo sem
 * travar o jogo.
 */
public final class BlackFire {
    private BlackFire() {}

    /** Limite de chamas por jogador (protege o desempenho do servidor; chamas ja postas nunca somem sozinhas). */
    public static final int MAX_PER_PLAYER = 4096;
    /** Chamas removidas por tick durante a limpeza. */
    private static final int CLEAR_PER_TICK = 256;
    /** Raio em que Shift + Amaterasu tambem apaga chamas SEM dono (de NPCs), para nao sobrarem fogos impossiveis de apagar. */
    private static final int UNOWNED_RADIUS = 16;

    private record Job(ResourceKey<Level> dim, BlockPos pos) {}

    private static final Deque<Job> CLEAR_QUEUE = new ArrayDeque<>();

    // ---------------------------------------------------------------- colocar

    /** Chama sem dono (NPCs / compatibilidade). */
    public static boolean place(ServerLevel lv, BlockPos pos) {
        return place(lv, pos, null);
    }

    public static boolean place(ServerLevel lv, BlockPos pos, @Nullable UUID owner) {
        BlockState cur = lv.getBlockState(pos);
        if (!(cur.isAir() || cur.canBeReplaced()) || !cur.getFluidState().isEmpty()) return false;
        BlockState fire = ModBlocks.BLACK_FIRE.get().defaultBlockState();
        if (!fire.canSurvive(lv, pos)) return false;
        if (owner != null && BlackFireData.get(lv).countOwned(owner) >= MAX_PER_PLAYER) return false;
        if (!lv.setBlockAndUpdate(pos, fire)) return false;
        BlackFireData.get(lv).setOwner(pos, owner); // onPlace registrou sem dono; aqui grava quem criou
        return true;
    }

    /** Planta fogo preto numa area quadrada ao redor de um ponto (acompanha o relevo). Sem dono: NPCs / compatibilidade. */
    public static int placeAround(ServerLevel lv, BlockPos center, int radius) {
        return placeAround(lv, center, radius, null);
    }

    public static int placeAround(ServerLevel lv, BlockPos center, int radius, @Nullable UUID owner) {
        int n = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 1; dy >= -2; dy--) {
                    if (place(lv, center.offset(dx, dy, dz), owner)) {
                        n++;
                        break;
                    }
                }
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- apagar

    /**
     * Shift + Amaterasu: apaga TODAS as chamas criadas por este jogador (em todas as dimensoes, carregadas ou nao) e
     * as chamas sem dono por perto. Chamas de outros jogadores e incendios comuns nunca sao tocados.
     */
    public static void extinguishOwn(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        UUID me = player.getUUID();
        int queued = 0;
        for (ServerLevel lv : server.getAllLevels()) {
            BlackFireData data = BlackFireData.get(lv);
            for (BlockPos pos : data.ownedBy(me)) {
                CLEAR_QUEUE.add(new Job(lv.dimension(), pos));
                queued++;
            }
            if (lv == player.level()) {
                for (BlockPos pos : data.unowned()) {
                    if (pos.closerThan(player.blockPosition(), UNOWNED_RADIUS)) {
                        CLEAR_QUEUE.add(new Job(lv.dimension(), pos));
                        queued++;
                    }
                }
            }
        }
        AmaterasuTrail.stop(me);
        int burning = AmaterasuTrail.cureVictims(server, me);
        player.displayClientMessage(Component.translatable("msg." + MangekyouAddon.MODID + ".extinguished", queued), true);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || CLEAR_QUEUE.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (int i = 0; i < CLEAR_PER_TICK && !CLEAR_QUEUE.isEmpty(); i++) {
            Job job = CLEAR_QUEUE.poll();
            ServerLevel lv = server.getLevel(job.dim());
            if (lv == null) continue;
            BlackFireData data = BlackFireData.get(lv);
            BlockPos pos = job.pos();
            // carrega o chunk se estiver descarregado (so a limpeza faz isso, em lotes pequenos por tick)
            ChunkPos cp = new ChunkPos(pos);
            lv.getChunkSource().getChunk(cp.x, cp.z, ChunkStatus.FULL, true);
            if (lv.getBlockState(pos).is(ModBlocks.BLACK_FIRE.get())) {
                lv.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            data.remove(pos);
        }
    }
}
