package com.narutotoaddon.mangekyou;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Estado do lado do cliente: implante e olhos cegos de cada jogador visivel (enviado pelo servidor). */
public final class ClientState {
    private static final Map<UUID, String> IMPLANTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> BLIND = new ConcurrentHashMap<>();
    private static final Map<UUID, String> BLIND_OWNER = new ConcurrentHashMap<>();
    private static final Map<UUID, String> EYES = new ConcurrentHashMap<>();
    public static volatile UUID self;

    private ClientState() {}

    public static void set(UUID player, String implantId, int blindMask, String blindOwner, String eyes) {
        if (implantId == null || implantId.isEmpty()) {
            IMPLANTS.remove(player);
            EYES.remove(player);
            BLIND.remove(player);
            BLIND_OWNER.remove(player);
            return;
        }
        IMPLANTS.put(player, implantId);
        if (eyes == null || eyes.isEmpty()) EYES.remove(player);
        else EYES.put(player, eyes);
        if (blindMask == 0) {
            BLIND.remove(player);
            BLIND_OWNER.remove(player);
        } else {
            BLIND.put(player, blindMask);
            if (blindOwner == null || blindOwner.isEmpty()) BLIND_OWNER.remove(player);
            else BLIND_OWNER.put(player, blindOwner);
        }
    }

    public static Implant get(UUID player) {
        return player == null ? null : Implant.byId(IMPLANTS.get(player));
    }

    /** Bit 1 = olho esquerdo cego, bit 2 = olho direito cego. */
    public static int blind(UUID player) {
        return player == null ? 0 : BLIND.getOrDefault(player, 0);
    }

    /** Implante que causou a cegueira (o seu Mangekyou define a textura cega); null se nao ha dono. */
    public static Implant blindOwner(UUID player) {
        return player == null ? null : Implant.byId(BLIND_OWNER.get(player));
    }

    /** Todos os olhos implantados do jogador (ou so o ativo, se o servidor nao mandou a lista). */
    public static java.util.List<Implant> eyes(UUID player) {
        java.util.List<Implant> list = EyeSet.parse(player == null ? "" : EYES.get(player));
        Implant active = get(player);
        if (active != null && !list.contains(active)) list.add(active);
        return list;
    }

    /** Jutsus de todos os meus olhos, sem repetir (o servidor valida o uso com a mesma uniao). */
    public static java.util.List<Ability> myAbilities() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        boolean eternal = mc.player != null && Implants.eternal(mc.player);
        java.util.List<Implant> owned = eyes(self);
        return EyeSet.abilities(owned, eternal || owned.contains(Implant.OBITO));
    }

    public static Implant mine() {
        return get(self);
    }

    public static int myBlind() {
        return blind(self);
    }
}
