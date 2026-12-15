package com.uchihahyuga.evolution;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Fase dos olhos de cada jogador, como o cliente sabe (preenchida por SyncPacket). Sem classes de cliente do MC. */
public final class ClientState {
    private static final Map<UUID, Integer> PHASES = new ConcurrentHashMap<>();

    private ClientState() {}

    public static void set(UUID id, int phase) {
        if (phase <= 0) PHASES.remove(id); else PHASES.put(id, phase);
    }

    public static int phase(UUID id) {
        return PHASES.getOrDefault(id, 0);
    }

    public static void clear() {
        PHASES.clear();
    }
}
