package com.uchihaultimate.mangekyou;

import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.core.EyeRules;
import com.uchihaultimate.eyes.ClientEyeCache;
import java.util.List;
import java.util.UUID;

/** Visao do lado do cliente: tudo sai do estado central sincronizado ({@link ClientEyeCache}); nada e guardado aqui. */
public final class ClientState {
    public static volatile UUID self;

    private ClientState() {}

    private static EyeData data(UUID player) {
        EyeData d = player == null ? null : ClientEyeCache.get(player);
        return d == null ? new EyeData() : d;
    }

    /** Olho ativo do jogador (Susanoo). */
    public static Implant get(UUID player) {
        return Implant.byId(EyeRules.resolveActive(data(player)));
    }

    /** Bit 1 = olho esquerdo cego, bit 2 = olho direito cego. */
    public static int blind(UUID player) {
        return data(player).blindMask;
    }

    public static List<Implant> eyes(UUID player) {
        EyeData d = data(player);
        return AbilityRules.implants(d.left, d.right, d.rinneUnlocked);
    }

    /** Jutsus de todos os meus olhos, sem repetir (o servidor valida o uso com a mesma regra). */
    public static List<Ability> myAbilities() {
        EyeData d = data(self);
        return AbilityRules.abilities(d.left, d.right, d.rinneUnlocked);
    }

    public static Implant mine() {
        Implant i = get(self);
        return i;
    }

    public static int myBlind() {
        return blind(self);
    }
}
