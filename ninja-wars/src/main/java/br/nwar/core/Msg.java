package br.nwar.core;

/** Mensagem traduzível. Argumentos VillageRef viram nomes de vila traduzidos no jogo. */
public record Msg(String key, Object... args) {
    public record VillageRef(String id) {}
    public static VillageRef v(String id) { return new VillageRef(id); }
}
