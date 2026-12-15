package com.uchihahyuga.evolution;

import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.UUID;

/** Integracao opcional (reflexao) com o addon rinnesharingan 1.0.0. So carrega classes dele se o mod existir. */
public final class RinneCompat {
    private static boolean serverInit;
    private static Method serverActive;
    private static boolean clientInit;
    private static Method clientActive;

    private RinneCompat() {}

    public static boolean present() {
        return Compat.loaded("rinnesharingan");
    }

    /** RinneState.isActive(ServerPlayer) */
    public static boolean serverActive(ServerPlayer p) {
        if (!present()) return false;
        try {
            if (!serverInit) {
                serverInit = true;
                serverActive = Class.forName("com.rinnesharingan.RinneState").getMethod("isActive", ServerPlayer.class);
            }
            return serverActive != null && (Boolean) serverActive.invoke(null, p);
        } catch (Throwable t) {
            UheMod.LOGGER.warn("RinneState.isActive indisponivel: {}", t.toString());
            serverActive = null;
            return false;
        }
    }

    /** ClientState.isActive(UUID) do addon (estado sincronizado no cliente). */
    public static boolean clientActive(UUID id) {
        if (!present()) return false;
        try {
            if (!clientInit) {
                clientInit = true;
                clientActive = Class.forName("com.rinnesharingan.ClientState").getMethod("isActive", UUID.class);
            }
            return clientActive != null && (Boolean) clientActive.invoke(null, id);
        } catch (Throwable t) {
            clientActive = null;
            return false;
        }
    }
}
