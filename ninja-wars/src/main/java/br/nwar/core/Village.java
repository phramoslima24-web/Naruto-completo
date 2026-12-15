package br.nwar.core;

import java.util.*;

/** Registro de vilas. Novas vilas: Village.register(new Village(...)) durante a inicialização do mod. */
public record Village(String id, String advancement, List<String> ninjaEntities) {
    private static final Map<String, Village> ALL = new LinkedHashMap<>();

    public static void register(Village v) { ALL.put(v.id(), v); }
    public static boolean exists(String id) { return ALL.containsKey(id); }
    public static Village get(String id) { return ALL.get(id); }
    public static Collection<Village> all() { return Collections.unmodifiableCollection(ALL.values()); }

    static {
        for (String id : new String[]{"konoha", "suna", "kiri", "kumo", "iwa"}) {
            List<String> ninjas = new ArrayList<>(List.of(
                    "narutoto:" + id + "_genin", "narutoto:" + id + "_chunin", "narutoto:" + id + "_jonin"));
            if (id.equals("konoha")) ninjas.add("narutoto:konoha_anbu");
            register(new Village(id, "narutoto:" + id, List.copyOf(ninjas)));
        }
    }
}
