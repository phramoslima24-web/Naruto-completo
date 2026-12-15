package br.narutoui;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Cfg {
    public static final ForgeConfigSpec SPEC;
    public static final Map<String, ForgeConfigSpec.BooleanValue> FLAGS = new LinkedHashMap<>();
    public static final ForgeConfigSpec.DoubleValue X, Y, SCALE, INTENSITY, VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("hud");
        for (String k : new String[]{"hud", "chakra", "vida", "dojutsu", "modos", "caminhos", "cla", "substituirHuds"})
            FLAGS.put(k, b.define(k, true));
        X = b.defineInRange("x", 0.01, 0.0, 1.0);
        Y = b.defineInRange("y", 0.30, 0.0, 1.0);
        SCALE = b.defineInRange("escala", 1.0, 0.6, 1.5);
        b.pop().push("efeitos");
        for (String k : new String[]{"sons", "particulas", "fxDojutsu", "fxSusanoo", "fxKamui", "fxModos", "fxCaminhos", "fxEdo"})
            FLAGS.put(k, b.define(k, true));
        FLAGS.put("desempenho", b.define("desempenho", false));
        INTENSITY = b.defineInRange("intensidade", 1.0, 0.0, 2.0);
        VOLUME = b.defineInRange("volume", 0.8, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    public static boolean on(String key) {
        return FLAGS.get(key).get();
    }

    private Cfg() {}
}
