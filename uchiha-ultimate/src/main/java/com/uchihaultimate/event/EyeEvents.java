package com.uchihaultimate.event;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.uchihaultimate.UchihaUltimate;
import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.EyeProgress;
import com.uchihaultimate.core.EyeService;
import com.uchihaultimate.core.EyeStore;
import com.uchihaultimate.entity.CorpseEntity;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeItem;
import com.uchihaultimate.eyes.EyeItems;
import com.uchihaultimate.eyes.EyeOrigin;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeType;
import com.uchihaultimate.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Eventos de servidor: persistencia (Clone), sincronizacao, tick, cadaveres, drops duplicados e comandos. */
@Mod.EventBusSubscriber(modid = UchihaUltimate.MODID)
public final class EyeEvents {
    private EyeEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        EyeService.tickRemoval(player);
        if (player.tickCount < 40 || player.tickCount % 5 != 0) return;
        EyeData data = EyeService.loadInitialized(player);
        EyeService.enforce(player, data, player.tickCount % 100 == 0);
    }

    /**
     * PERSISTENCIA: os olhos, o historico, o sorteio inicial, o Eterno e o Rinne sobrevivem a morte (e ao retorno do End)
     * porque o NBT central e copiado EXPLICITAMENTE para o novo corpo. Prioridade alta: antes dos outros mods lerem.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClone(PlayerEvent.Clone event) {
        EyeStore.copyOnClone(event.getOriginal(), event.getEntity());
        // seleciona o jutsu proprio escolhido (tecla H) tambem
        var from = event.getOriginal().getPersistentData();
        if (from.contains("mkaddon_sel")) event.getEntity().getPersistentData().putInt("mkaddon_sel", from.getInt("mkaddon_sel"));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EyeService.sync(player, EyeStore.load(player));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EyeService.forget(player);
            EyeService.sync(player, EyeStore.load(player));
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EyeService.sync(player, EyeStore.load(player));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EyeService.forget(player);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EyeService.cancelRemoval(player);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        Entity target = event.getTarget();
        if (event.getEntity() instanceof ServerPlayer viewer && target instanceof ServerPlayer other) {
            EyeService.syncTo(viewer, other);
        }
    }

    // ------------------------------------------------------------------ olhos originais do NarutoTo

    /**
     * Os olhos ORIGINAIS do NarutoTo (sharingan_eyeball / byakugan_eyeball) passam a abrir a MESMA interface de
     * transplante dos olhos do addon: um unico sistema de transplante, com lado esquerdo/direito, historico, origem e
     * as mesmas validacoes. O handler original do NarutoTo (um olho so, bloqueado para Uchiha/Hyuuga) nao e chamado
     * porque o evento e cancelado aqui (prioridade maxima); o codigo do NarutoTo nao e alterado.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseOriginalEyeball(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof EyeItem) return; // os itens do addon tratam o proprio uso
        if (EyeItems.describe(event.getItemStack()) == null) return;
        boolean client = event.getLevel().isClientSide;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(client));
        if (client) {
            net.minecraft.world.InteractionHand hand = event.getHand();
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.uchihaultimate.eyes.client.EyeClientHooks.openTransplantScreen(hand));
        }
    }

    // ------------------------------------------------------------------ cadaveres

    /** Mobs ninjas do Narutoto deixam o corpo no chao ao morrer. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNinjaDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !CorpseRules.isNinjaCorpse(entity)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null) return;
        CorpseEntity corpse = ModRegistry.CORPSE.get().create(entity.level());
        if (corpse == null) return;
        corpse.setup(key.toString(), entity.getYRot());
        corpse.moveTo(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), 0.0F);
        entity.level().addFreshEntity(corpse);
    }

    /** SHIFT + botao direito num cadaver = extrair um olho (validado no servidor). */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof CorpseEntity)) return;
        boolean client = event.getEntity().level().isClientSide;
        if (event.getEntity().isShiftKeyDown() && event.getHand() == InteractionHand.MAIN_HAND) {
            if (!client && event.getEntity() instanceof ServerPlayer sp) EyeService.extractFromCorpse(sp, event.getTarget());
            event.setCancellationResult(InteractionResult.sidedSuccess(client));
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ drops duplicados do Narutoto

    /**
     * O Narutoto larga os olhos do Itachi, do Sasuke e dos Uchiha comuns no proprio LivingDeathEvent (nao em
     * LivingDropsEvent), entao nao da para filtrar a lista de drops. Em vez disso, logo apos o handler dele
     * (prioridade LOWEST) e de novo no tick seguinte, removemos esses ItemEntity recem-criados: o olho agora so vem da
     * extracao do cadaver, sem duplicar.
     */
    private static final java.util.Set<String> DUP_NPCS = java.util.Set.of("itachi_npc", "sasuke_npc",
            "uchiha_npc_1", "uchiha_npc_2", "uchiha_npc_3", "hyuga_npc", "neji_npc");
    private static final java.util.Set<String> DUP_ITEMS = java.util.Set.of("itachi_eyeball", "sharingan_eyeball", "byakugan_eyeball");

    private record Sweep(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 pos, int[] ticks) {}

    private static final List<Sweep> SWEEPS = new ArrayList<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNarutotoNpcDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (key == null || !key.getNamespace().equals("narutoto") || !DUP_NPCS.contains(key.getPath())) return;
        Sweep sweep = new Sweep(level, e.position(), new int[] {3});
        sweepNow(sweep);
        SWEEPS.add(sweep);
    }

    private static void sweepNow(Sweep s) {
        var box = new net.minecraft.world.phys.AABB(s.pos().x - 3, s.pos().y - 3, s.pos().z - 3, s.pos().x + 3, s.pos().y + 3, s.pos().z + 3);
        for (ItemEntity item : s.level().getEntitiesOfClass(ItemEntity.class, box, i -> i.getAge() <= 5)) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem().getItem());
            if (id != null && id.getNamespace().equals("narutoto") && DUP_ITEMS.contains(id.getPath())) item.discard();
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SWEEPS.isEmpty()) return;
        SWEEPS.removeIf(s -> {
            sweepNow(s);
            return --s.ticks()[0] <= 0;
        });
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SWEEPS.clear();
    }

    // ------------------------------------------------------------------ comandos (permissao 2)

    private static final String[] TYPES = {"normal", "removido", "byakugan", "sharingan", "mangekyo", "eternal", "rinnegan"};

    /** /olhos status [jogador] | /olhos evolucao [jogador] | /olhos definir <jogador> <esquerdo|direito> <tipo> [dono] */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("olhos")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("jogador", EntityArgument.player())
                                .executes(ctx -> status(ctx.getSource(), EntityArgument.getPlayer(ctx, "jogador")))))
                .then(Commands.literal("evolucao")
                        .executes(ctx -> evolucao(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("jogador", EntityArgument.player())
                                .executes(ctx -> evolucao(ctx.getSource(), EntityArgument.getPlayer(ctx, "jogador")))))
                .then(Commands.literal("definir")
                        .then(Commands.argument("jogador", EntityArgument.player())
                                .then(Commands.argument("lado", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(new String[] {"esquerdo", "direito"}, b))
                                        .then(Commands.argument("tipo", StringArgumentType.word())
                                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(TYPES, b))
                                                .executes(ctx -> define(ctx.getSource(), EntityArgument.getPlayer(ctx, "jogador"),
                                                        StringArgumentType.getString(ctx, "lado"), StringArgumentType.getString(ctx, "tipo"), ""))
                                                .then(Commands.argument("dono", StringArgumentType.word())
                                                        .executes(ctx -> define(ctx.getSource(), EntityArgument.getPlayer(ctx, "jogador"),
                                                                StringArgumentType.getString(ctx, "lado"), StringArgumentType.getString(ctx, "tipo"),
                                                                StringArgumentType.getString(ctx, "dono")))))))));
    }

    private static int status(CommandSourceStack source, ServerPlayer target) {
        EyeData d = EyeStore.load(target);
        source.sendSuccess(() -> Component.literal(target.getGameProfile().getName()
                + ": esquerdo = " + d.left.type.id + (d.left.owner.isEmpty() ? "" : " (" + d.left.owner + ")") + origin(d.left)
                + ", direito = " + d.right.type.id + (d.right.owner.isEmpty() ? "" : " (" + d.right.owner + ")") + origin(d.right)
                + " | sorteio = " + (d.awakened ? d.awakenedOwner : "pendente")
                + " | eterno = " + d.eternalUnlocked + " | rinne = " + d.rinneUnlocked
                + " | cego = " + d.blindMask + " | historico = " + d.history()), false);
        return 1;
    }

    private static String origin(Eye eye) {
        return eye.hasOrigin() ? " <" + EyeOrigin.displayName(eye.origin) + ">" : "";
    }

    /** /olhos evolucao [jogador]: andamento de cada evolucao (Mangekyou, Eterno, Rinnegan, Rinne Sharingan). */
    private static int evolucao(CommandSourceStack source, ServerPlayer target) {
        EyeData d = EyeStore.load(target);
        StringBuilder sb = new StringBuilder(target.getGameProfile().getName()).append(':');
        for (EyeProgress.Step st : EyeProgress.steps(d)) {
            sb.append("\n - ").append(st.id().key).append(": ").append(st.done() ? "completo" : st.have() + "/" + st.need())
                    .append(st.arg().isEmpty() ? "" : " (" + st.arg() + ")");
        }
        String text = sb.toString();
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int define(CommandSourceStack source, ServerPlayer target, String lado, String tipo, String dono) {
        EyeSide side = lado.startsWith("e") ? EyeSide.LEFT : lado.startsWith("d") ? EyeSide.RIGHT : null;
        EyeType type = null;
        for (EyeType candidate : EyeType.values()) {
            if (candidate.id.equals(tipo) || (tipo.equals("removido") && candidate == EyeType.REMOVED)) type = candidate;
        }
        if (side == null || type == null) {
            source.sendFailure(Component.literal("Uso: /olhos definir <jogador> <esquerdo|direito> <normal|removido|byakugan|sharingan|mangekyo|eternal|rinnegan> [dono]"));
            return 0;
        }
        EyeService.forceSet(target, side, new Eye(type, dono));
        source.sendSuccess(() -> Component.literal("Olho definido."), true);
        return 1;
    }
}
