package br.narutoui;

public class Ausentes {
    public static void main(String[] args) {
        State s = State.read(new net.minecraft.client.player.LocalPlayer());
        if (s.form != 0 || s.bundled != -1 || !s.clan.isEmpty() || s.cooldowns.length != 0) throw new AssertionError("estado nao vazio");
        if (s.techniqueName() != null || s.bundledName() != null) throw new AssertionError("nome sem modulo");
        s.clanName(); s.gradeName(); s.repTitle();
        if (!Transitions.between(s, s).isEmpty()) throw new AssertionError("evento sem modulo");
        System.out.println("modulos ausentes: ok");
    }
}
