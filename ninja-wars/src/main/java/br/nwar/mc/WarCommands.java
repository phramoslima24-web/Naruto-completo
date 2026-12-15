package br.nwar.mc;

import br.nwar.NinjaWarsMod;
import br.nwar.core.Msg;
import br.nwar.core.Politics;
import br.nwar.core.Village;
import br.nwar.core.War;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = NinjaWarsMod.ID)
public final class WarCommands {
    private interface KageAction { Msg run(Politics p, ServerPlayer player, String village, long now); }
    private interface VillageAction { Msg run(Politics p, String mine, String other, long now); }
    private interface Cmd { int run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException; }

    private static LiteralArgumentBuilder<CommandSourceStack> lit(String name) { return Commands.literal(name); }

    private static RequiredArgumentBuilder<CommandSourceStack, String> villageArg() {
        return Commands.argument("vila", StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(Village.all().stream().map(Village::id), b));
    }

    private static int result(CommandSourceStack src, Msg error) {
        Service.flush(src.getServer());
        if (error != null) {
            src.sendFailure(Service.text(error));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("nwar.done"), false);
        return 1;
    }

    private static int show(CommandSourceStack src, List<Component> lines) {
        lines.forEach(line -> src.sendSuccess(() -> line, false));
        return 1;
    }

    /** Executa uma ação que exige ser o Kage da própria vila. */
    private static int asKage(CommandSourceStack src, KageAction action) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Politics p = Service.politics(player.server);
        String village = Service.villageOf(player);
        if (village == null) return result(src, new Msg("nwar.error.no_village"));
        if (!p.isKage(player.getUUID(), village)) return result(src, new Msg("nwar.error.not_kage"));
        return result(src, action.run(p, player, village, Service.now(player.server)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> kageVillage(String name, VillageAction action) {
        return lit(name).then(villageArg().executes(c -> {
            String other = StringArgumentType.getString(c, "vila");
            return asKage(c.getSource(), (p, player, mine, now) -> action.run(p, mine, other, now));
        }));
    }

    /** Aceitar/recusar paz: a vila é opcional quando há apenas uma proposta. */
    private static LiteralArgumentBuilder<CommandSourceStack> peaceAnswer(String name, boolean accept) {
        Cmd withoutArg = c -> asKage(c.getSource(), (p, player, mine, now) -> {
            List<Politics.Proposal> open = p.proposals.stream()
                    .filter(x -> x.type().equals(Politics.PEACE) && x.to().equals(mine) && x.expires() >= now)
                    .toList();
            return open.size() == 1 ? p.answer(Politics.PEACE, open.get(0).from(), mine, accept, now)
                    : new Msg("nwar.error.no_proposal");
        });
        return kageVillage(name, (p, mine, other, now) -> p.answer(Politics.PEACE, other, mine, accept, now))
                .executes(withoutArg::run);
    }

    /** OP ou o Kage atual daquela vila podem nomear um sucessor. */
    private static int appoint(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        ServerPlayer target = EntityArgument.getPlayer(c, "jogador");
        String village = Service.villageOf(target);
        if (village == null) return result(src, new Msg("nwar.error.no_village"));
        Politics p = Service.politics(src.getServer());
        if (!src.hasPermission(2)) {
            ServerPlayer actor = src.getPlayerOrException();
            if (!p.isKage(actor.getUUID(), village) || !village.equals(Service.villageOf(actor))) {
                return result(src, new Msg("nwar.error.not_kage"));
            }
        }
        return result(src, p.appoint(village, village, target.getUUID(), target.getGameProfile().getName(),
                Service.now(src.getServer())));
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(lit("kage")
                .then(lit("info").executes(c -> show(c.getSource(), Panel.kages(c.getSource().getServer()))))
                .then(lit("nomear").then(Commands.argument("jogador", EntityArgument.player())
                        .executes(WarCommands::appoint)))
                .then(lit("remover").requires(s -> s.hasPermission(2)).then(villageArg().executes(c -> {
                    var server = c.getSource().getServer();
                    return result(c.getSource(), Service.politics(server)
                            .removeKage(StringArgumentType.getString(c, "vila"), Service.now(server)));
                })))
                .then(lit("renunciar").executes(c -> asKage(c.getSource(),
                        (p, player, village, now) -> p.removeKage(village, now)))));

        event.getDispatcher().register(lit("guerra")
                .then(kageVillage("declarar", (p, mine, other, now) -> p.declareWar(mine, other, now)))
                .then(kageVillage("apoiar", (p, mine, other, now) -> p.support(mine, other, now)))
                .then(kageVillage("acordo", (p, mine, other, now) -> p.proposePeace(mine, other, now)))
                .then(peaceAnswer("aceitar", true))
                .then(peaceAnswer("recusar", false))
                .then(lit("render").executes(c -> asKage(c.getSource(),
                        (p, player, village, now) -> p.surrender(village, now))))
                .then(lit("mobilizar").executes(c -> asKage(c.getSource(),
                        (p, player, village, now) -> Mobilization.mobilize(player, village))))
                .then(lit("status").executes(c -> show(c.getSource(), Panel.wars(c.getSource().getServer()))))
                .then(lit("historico")
                        .executes(c -> history(c.getSource(), 1))
                        .then(Commands.argument("pagina", IntegerArgumentType.integer(1))
                                .executes(c -> history(c.getSource(), IntegerArgumentType.getInteger(c, "pagina")))))
                .then(lit("participar").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    Politics p = Service.politics(player.server);
                    String village = Service.villageOf(player);
                    return result(c.getSource(), p.join(player.getUUID(), player.getGameProfile().getName(), village,
                            village != null && p.isKage(player.getUUID(), village)));
                }))
                .then(lit("sair").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return result(c.getSource(), Service.politics(player.server)
                            .leave(player.getUUID(), Service.villageOf(player), false));
                }))
                .then(lit("convocar").then(Commands.argument("jogador", EntityArgument.player()).executes(c -> {
                    ServerPlayer target = EntityArgument.getPlayer(c, "jogador");
                    return asKage(c.getSource(), (p, player, village, now) -> {
                        if (!village.equals(Service.villageOf(target))) {
                            return new Msg("nwar.error.not_member", target.getGameProfile().getName(), Msg.v(village));
                        }
                        Msg error = p.join(target.getUUID(), target.getGameProfile().getName(), village, true);
                        if (error == null) target.sendSystemMessage(Component.translatable("nwar.summoned"));
                        return error;
                    });
                })))
                .then(lit("dispensar").then(Commands.argument("jogador", EntityArgument.player()).executes(c -> {
                    ServerPlayer target = EntityArgument.getPlayer(c, "jogador");
                    return asKage(c.getSource(), (p, player, village, now) -> village.equals(Service.villageOf(target))
                            ? p.leave(target.getUUID(), village, true)
                            : new Msg("nwar.error.not_participant"));
                })))
                .then(lit("encerrar").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(c -> {
                            var server = c.getSource().getServer();
                            return result(c.getSource(), Service.politics(server)
                                    .cancel(IntegerArgumentType.getInteger(c, "id"), Service.now(server)));
                        }))));

        event.getDispatcher().register(lit("vila")
                .then(lit("info").executes(c -> {
                    show(c.getSource(), Panel.villages(c.getSource().getServer()));
                    return show(c.getSource(), Panel.relations(c.getSource().getServer()));
                }))
                .then(lit("painel").executes(c -> {
                    Net.sendPanel(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(lit("alianca")
                        .then(kageVillage("propor", (p, mine, other, now) -> p.proposeAlliance(mine, other, now)))
                        .then(kageVillage("aceitar",
                                (p, mine, other, now) -> p.answer(Politics.ALLIANCE, other, mine, true, now)))
                        .then(kageVillage("recusar",
                                (p, mine, other, now) -> p.answer(Politics.ALLIANCE, other, mine, false, now)))
                        .then(kageVillage("encerrar", (p, mine, other, now) -> p.endAlliance(mine, other, now))))
                .then(lit("rivalidade")
                        .then(kageVillage("declarar", (p, mine, other, now) -> p.declareRivalry(mine, other, now)))
                        .then(kageVillage("encerrar", (p, mine, other, now) -> p.endRivalry(mine, other, now)))));
    }

    /** Guerras encerradas, das mais recentes para as mais antigas (8 por página). */
    private static int history(CommandSourceStack src, int page) {
        List<War> ended = Service.politics(src.getServer()).wars.stream()
                .filter(w -> w.status == War.Status.ENDED).toList();
        if (ended.isEmpty()) return show(src, List.of(Component.translatable("nwar.no_history")));
        int to = ended.size() - (page - 1) * 8;
        if (to <= 0) {
            src.sendFailure(Component.translatable("nwar.error.no_page", (ended.size() + 7) / 8));
            return 0;
        }
        for (int i = to - 1; i >= Math.max(0, to - 8); i--) {
            Component line = Panel.endedLine(ended.get(i));
            src.sendSuccess(() -> line, false);
        }
        return 1;
    }
}
