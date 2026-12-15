package com.narutotoaddon.mangekyou;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Novo Amaterasu: enquanto o jogador MANTEM a tecla pressionada, as chamas negras acompanham continuamente para onde
 * ele olha, deixando um rastro de chamas ate onde a mira passou. Tudo e controlado no servidor.
 *
 * - As chamas sao o bloco "Fogo Preto" (sem entidades), gravadas em BlackFireData com o dono.
 * - Elas NAO somem sozinhas: so Shift + usar o Amaterasu de novo apaga as do proprio jogador (BlackFire.extinguishOwn).
 * - Quem e atingido recebe a queimadura ORIGINAL do Narutoto: a marca "get_amaterasu = 1" nos dados do ser vivo, tratada
 *   pelo GetAmaterasuProcedure do proprio Narutoto (dano do tipo narutoto:amaterasu e particulas pretas). Nenhum dano
 *   proprio e criado aqui.
 */
public final class AmaterasuTrail {
    private AmaterasuTrail() {}

    private static final double RANGE = 24.0D;
    /** Maximo de blocos de rastro por tick (a mira pode girar rapido). */
    private static final int MAX_STEPS = 48;
    /** Sem sinal do cliente por este tempo (ticks) = tecla solta / desconectou: o rastro para. */
    private static final int HEARTBEAT_TIMEOUT = 30;

    private static final class Channel {
        BlockPos last;
        long lastBeat;
    }

    private static final Map<UUID, Channel> ACTIVE = new HashMap<>();
    /** Seres atingidos por cada jogador (para curar a queimadura quando ele apagar as chamas). */
    private static final Map<UUID, Set<UUID>> VICTIMS = new HashMap<>();

    public static boolean isActive(UUID player) {
        return ACTIVE.containsKey(player);
    }

    public static void start(ServerPlayer p) {
        Channel c = new Channel();
        c.lastBeat = p.level().getGameTime();
        ACTIVE.put(p.getUUID(), c);
        p.level().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
    }

    public static void stop(UUID player) {
        ACTIVE.remove(player);
    }

    /** O cliente ainda esta segurando a tecla. */
    public static void heartbeat(ServerPlayer p) {
        Channel c = ACTIVE.get(p.getUUID());
        if (c != null) c.lastBeat = p.level().getGameTime();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient() || !(e.player instanceof ServerPlayer p)) return;
        Channel c = ACTIVE.get(p.getUUID());
        if (c == null) return;
        long now = p.level().getGameTime();
        if (!p.isAlive() || p.isSpectator() || now - c.lastBeat > HEARTBEAT_TIMEOUT || !Implants.mangekyouActive(p)) {
            ACTIVE.remove(p.getUUID());
            return;
        }
        ServerLevel lv = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getViewVector(1.0F).scale(RANGE));
        BlockHitResult hit = lv.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 aim = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        BlockPos target = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().relative(hit.getDirection())
                : BlockPos.containing(aim);

        // rastro continuo do ultimo ponto atingido ate o ponto atual
        BlockPos from = c.last == null || c.last.distSqr(target) > 64 * 64 ? target : c.last;
        int placed = lineOfFire(lv, p, from, target);
        c.last = target;

        // queima quem esta no ponto atingido (queimadura original do Narutoto)
        AABB box = new AABB(BlockPos.containing(aim)).inflate(1.5D);
        for (LivingEntity victim : lv.getEntitiesOfClass(LivingEntity.class, box, x -> canBurn(p, x))) {
            victim.getPersistentData().putDouble("get_amaterasu", 1.0D);
            VICTIMS.computeIfAbsent(p.getUUID(), k -> new HashSet<>()).add(victim.getUUID());
        }
        if (placed > 0 || p.tickCount % 4 == 0) {
            lv.sendParticles(ParticleTypes.SQUID_INK, aim.x, aim.y + 0.3D, aim.z, 6, 0.4D, 0.3D, 0.4D, 0.02D);
        }
    }

    private static boolean canBurn(ServerPlayer owner, LivingEntity x) {
        if (x == owner || !x.isAlive() || x.isSpectator()) return false;
        if (x instanceof Player pl && (pl.isCreative() || pl.isSpectator())) return false;
        if (x instanceof TamableAnimal t && t.isOwnedBy(owner)) return false;
        return true;
    }

    /** Planta chamas na reta entre dois pontos (a mira passou por ali), no maximo MAX_STEPS por tick. */
    private static int lineOfFire(ServerLevel lv, ServerPlayer p, BlockPos a, BlockPos b) {
        int dx = b.getX() - a.getX(), dy = b.getY() - a.getY(), dz = b.getZ() - a.getZ();
        int steps = Math.min(MAX_STEPS, Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))));
        int placed = 0;
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 1.0D : (double) i / steps;
            BlockPos at = new BlockPos(a.getX() + (int) Math.round(dx * t), a.getY() + (int) Math.round(dy * t),
                    a.getZ() + (int) Math.round(dz * t));
            // acompanha o relevo: tenta o bloco e os de baixo ate achar chao
            for (int off = 1; off >= -2; off--) {
                if (BlackFire.place(lv, at.offset(0, off, 0), p.getUUID())) {
                    placed++;
                    break;
                }
            }
        }
        return placed;
    }

    /** Remove a queimadura (get_amaterasu) de quem este jogador atingiu e esta carregado. Retorna quantos foram curados. */
    public static int cureVictims(MinecraftServer server, UUID owner) {
        Set<UUID> victims = VICTIMS.remove(owner);
        if (victims == null) return 0;
        int n = 0;
        for (UUID id : victims) {
            for (ServerLevel lv : server.getAllLevels()) {
                Entity ent = lv.getEntity(id);
                if (ent != null) {
                    ent.getPersistentData().putDouble("get_amaterasu", 0.0D);
                    n++;
                    break;
                }
            }
        }
        return n;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        ACTIVE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        ACTIVE.remove(e.getEntity().getUUID());
    }
}
