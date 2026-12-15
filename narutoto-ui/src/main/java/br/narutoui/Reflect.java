package br.narutoui;

import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.capabilities.Capability;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Leitura por reflexao: cada parte e opcional e pode estar ausente sem quebrar este mod. */
final class Reflect {
    private static final Map<String, Optional<Class<?>>> CLASSES = new HashMap<>();

    static Class<?> type(String name) {
        return CLASSES.computeIfAbsent(name, n -> {
            try {
                return Optional.of(Class.forName(n, false, Reflect.class.getClassLoader()));
            } catch (ClassNotFoundException | LinkageError e) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    static Object field(String cls, String name) {
        return get(type(cls), null, name);
    }

    /** Campo estatico nao publico (dev.rinneganpaths.ClientEvents.selected). */
    static Object hidden(String cls, String name) {
        Class<?> c = type(cls);
        if (c == null) return null;
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    static Object of(Object target, String name) {
        return target == null ? null : get(target.getClass(), target, name);
    }

    private static Object get(Class<?> c, Object target, String name) {
        if (c == null) return null;
        try {
            Field f = c.getField(name);
            return f.get(target);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    static Object call(String cls, Object target, String method, Class<?>[] types, Object... args) {
        Class<?> c = target != null ? target.getClass() : type(cls);
        if (c == null) return null;
        try {
            Method m = c.getMethod(method, types);
            return m.invoke(target, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    static Object vars(Entity e) {
        Object cap = field("net.mcreator.narutoto.network.NarutotoModVariables", "PLAYER_VARIABLES_CAPABILITY");
        return cap instanceof Capability<?> c ? e.getCapability(c).resolve().orElse(null) : null;
    }

    static double num(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        return v instanceof Boolean b && b ? 1 : 0;
    }

    private Reflect() {}
}
