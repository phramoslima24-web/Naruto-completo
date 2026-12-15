package br.com.obitomanguekyou;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

/** Acesso por reflexao as variaveis do jogador do Narutoto (NarutotoModVariables.PlayerVariables). */
final class Narutoto {
    private Narutoto() {}

    private static Capability<?> cap;
    private static boolean capTried;
    private static final Map<String, Field> FIELDS = new HashMap<>();

    private static Capability<?> cap() {
        if (!capTried) {
            capTried = true;
            try {
                Class<?> c = Class.forName("net.mcreator.narutoto.network.NarutotoModVariables");
                cap = (Capability<?>) c.getField("PLAYER_VARIABLES_CAPABILITY").get(null);
            } catch (Throwable t) {
                System.err.println("[obito_manguekyou] PLAYER_VARIABLES_CAPABILITY nao encontrada: " + t);
            }
        }
        return cap;
    }

    static Object vars(Entity e) {
        Capability<?> c = cap();
        if (c == null || e == null) return null;
        LazyOptional<?> lo = e.getCapability(c);
        return lo.resolve().orElse(null);
    }

    private static Field field(Object vars, String name) throws NoSuchFieldException {
        Field f = FIELDS.get(name);
        if (f == null) {
            f = vars.getClass().getField(name);
            FIELDS.put(name, f);
        }
        return f;
    }

    static double getDouble(Entity e, String name, double def) {
        try {
            Object v = vars(e);
            return v == null ? def : field(v, name).getDouble(v);
        } catch (Throwable t) {
            return def;
        }
    }

    static String getString(Entity e, String name, String def) {
        try {
            Object v = vars(e);
            Object o = v == null ? null : field(v, name).get(v);
            return o == null ? def : o.toString();
        } catch (Throwable t) {
            return def;
        }
    }

    static boolean setString(Entity e, String name, String value) {
        try {
            Object v = vars(e);
            if (v == null) return false;
            field(v, name).set(v, value);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static void sync(Entity e) {
        try {
            Object v = vars(e);
            if (v != null) v.getClass().getMethod("syncPlayerVariables", Entity.class).invoke(v, e);
        } catch (Throwable t) {
            System.err.println("[obito_manguekyou] sync falhou: " + t);
        }
    }

    /** Chama um procedure estatico do Narutoto do tipo execute(Entity). */
    static void callProcedure(String simpleName, Entity e) {
        try {
            Class.forName("net.mcreator.narutoto.procedures." + simpleName)
                    .getMethod("execute", Entity.class).invoke(null, e);
        } catch (Throwable t) {
            System.err.println("[obito_manguekyou] " + simpleName + " falhou: " + t);
        }
    }
}
