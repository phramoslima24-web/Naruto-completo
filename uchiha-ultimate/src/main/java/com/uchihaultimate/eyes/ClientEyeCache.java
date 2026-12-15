package com.uchihaultimate.eyes;

import com.uchihaultimate.core.EyeData;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Copia, no cliente, do estado central de cada jogador visivel (preenchida por EyesSyncPacket). */
public final class ClientEyeCache {
    private ClientEyeCache() {}

    private static final Map<UUID, EyeData> CACHE = new ConcurrentHashMap<>();

    public static void put(UUID id, EyeData data) {
        CACHE.put(id, data);
    }

    public static EyeData get(UUID id) {
        return id == null ? null : CACHE.get(id);
    }

    public static void clear() {
        CACHE.clear();
    }
}
