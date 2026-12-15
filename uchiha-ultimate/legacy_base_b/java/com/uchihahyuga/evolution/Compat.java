package com.uchihahyuga.evolution;

import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Acesso por reflexao as variaveis de jogador do NarutoTo (NarutotoModVariables.PlayerVariables).
 * Nenhuma classe do NarutoTo e referenciada em tempo de compilacao.
 */
public final class Compat {
    private static boolean initDone;
    private static Capability<?> cap;
    private static Class<?> varsClass;
    private static Method syncMethod;
    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<>();

    private Compat() {}

    public static boolean loaded(String modid) {
        return ModList.get().isLoaded(modid);
    }

    private static synchronized boolean init() {
        if (initDone) return cap != null;
        initDone = true;
        try {
            Class<?> v = Class.forName("net.mcreator.narutoto.network.NarutotoModVariables");
            cap = (Capability<?>) v.getField("PLAYER_VARIABLES_CAPABILITY").get(null);
            varsClass = Class.forName("net.mcreator.narutoto.network.NarutotoModVariables$PlayerVariables");
            syncMethod = varsClass.getMethod("syncPlayerVariables", Entity.class);
        } catch (Throwable t) {
            UheMod.LOGGER.error("Nao foi possivel acessar NarutotoModVariables por reflexao", t);
            cap = null;
        }
        return cap != null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object vars(Entity e) {
        if (e == null || !init()) return null;
        return e.getCapability((Capability) cap).resolve().orElse(null);
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field f = FIELDS.get(name);
        if (f == null) {
            f = varsClass.getField(name);
            FIELDS.put(name, f);
        }
        return f;
    }

    public static double getDouble(Entity e, String name, double def) {
        Object v = vars(e);
        if (v == null) return def;
        try {
            return field(name).getDouble(v);
        } catch (Throwable t) {
            return def;
        }
    }

    public static String getString(Entity e, String name, String def) {
        Object v = vars(e);
        if (v == null) return def;
        try {
            Object o = field(name).get(v);
            return o == null ? def : o.toString();
        } catch (Throwable t) {
            return def;
        }
    }

    public static boolean getBoolean(Entity e, String name, boolean def) {
        Object v = vars(e);
        if (v == null) return def;
        try {
            return field(name).getBoolean(v);
        } catch (Throwable t) {
            return def;
        }
    }

    /** Define uma variavel double; se {@code sync} for true (somente servidor), propaga para os clientes como o NarutoTo faz. */
    public static void setDouble(Entity e, String name, double value, boolean sync) {
        Object v = vars(e);
        if (v == null) return;
        try {
            field(name).setDouble(v, value);
            if (sync && !e.level().isClientSide) syncMethod.invoke(v, e);
        } catch (Throwable t) {
            UheMod.LOGGER.warn("Falha ao definir {}: {}", name, t.toString());
        }
    }
}
