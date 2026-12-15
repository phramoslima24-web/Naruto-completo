package br.nwar.api;

import br.nwar.core.Politics;
import br.nwar.core.Village;
import br.nwar.core.War;
import br.nwar.mc.Service;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ponto de integração para outros addons (ex.: Clan Expansion). Somente leitura e apenas no lado servidor,
 * na thread principal do servidor. Os retornos são cópias: alterá-las não muda o estado do Ninja Wars.
 * Os métodos já existentes mantêm a assinatura.
 */
public final class NinjaWarsApi {
    private NinjaWarsApi() {}

    /** Cópia imutável de uma guerra ativa. {@code sideA} é o lado do atacante. */
    public record WarInfo(int id, String attacker, String defender, Set<String> sideA, Set<String> sideB,
                          int scoreA, int scoreB, int goal, boolean preparing) {}

    /** Ids das vilas registradas (konoha, suna, kiri, kumo, iwa e as que outros addons registrarem). */
    public static List<String> villages() {
        List<String> ids = new ArrayList<>();
        for (Village v : Village.all()) ids.add(v.id());
        return Collections.unmodifiableList(ids);
    }

    public static Optional<String> villageOf(ServerPlayer player) {
        return Optional.ofNullable(Service.villageOf(player));
    }

    public static Optional<UUID> kageOf(MinecraftServer server, String village) {
        Politics.Kage kage = Service.politics(server).kages.get(village);
        return Optional.ofNullable(kage).map(k -> k.id);
    }

    public static boolean isKage(MinecraftServer server, UUID player, String village) {
        return Service.politics(server).isKage(player, village);
    }

    public static boolean areAllied(MinecraftServer server, String a, String b) {
        return Service.politics(server).allied(a, b);
    }

    public static boolean areRivals(MinecraftServer server, String a, String b) {
        return Service.politics(server).rivals(a, b);
    }

    public static Set<String> alliesOf(MinecraftServer server, String village) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Service.politics(server).alliesOf(village)));
    }

    public static Set<String> rivalsOf(MinecraftServer server, String village) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Service.politics(server).rivalsOf(village)));
    }

    /** As duas vilas estão em lados opostos de uma guerra ativa (líderes ou apoiadores). */
    public static boolean areAtWar(MinecraftServer server, String a, String b) {
        War war = Service.politics(server).activeWar(a);
        return war != null && war.enemies(a, b);
    }

    public static Optional<WarInfo> activeWar(MinecraftServer server, String village) {
        Politics p = Service.politics(server);
        War w = p.activeWar(village);
        if (w == null) return Optional.empty();
        return Optional.of(new WarInfo(w.id, w.attacker, w.defender,
                Collections.unmodifiableSet(new LinkedHashSet<>(w.sideA)),
                Collections.unmodifiableSet(new LinkedHashSet<>(w.sideB)),
                w.scoreA, w.scoreB, w.goal, w.preparing(Service.now(server))));
    }

    /** O jogador está inscrito (e ainda na mesma vila) na guerra ativa da sua vila. */
    public static boolean isEnrolled(MinecraftServer server, ServerPlayer player) {
        String village = Service.villageOf(player);
        if (village == null) return false;
        War w = Service.politics(server).activeWar(village);
        if (w == null) return false;
        War.Participant part = w.participants.get(player.getUUID());
        return part != null && part.enrolled && part.village.equals(village);
    }
}
