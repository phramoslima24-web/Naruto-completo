package br.narutoui;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/** Fotografia, por tick, do que o cliente ja recebeu dos outros mods. */
final class State extends Snapshot {
    private static final String PATHS = "br.com.narutoto.rinnegan.client.ClientState";
    private static final String CLANS = "com.narutotoaddon.clanexpansion.client.ClientClanData";

    /** Indice do Caminho na versao embutida (dev.rinneganpaths); -1 se ela nao estiver instalada. */
    int bundled = -1;

    static State read(LocalPlayer p) {
        State s = new State();
        Object v = Reflect.vars(p);
        s.chakra = Reflect.num(Reflect.of(v, "chakra"));
        s.chakraMax = Reflect.num(Reflect.of(v, "chakra_maximum"));
        s.form = (int) Reflect.num(Reflect.of(v, "if_sharigan"));
        s.byakugan = Reflect.num(Reflect.of(v, "if_byakugan"));
        s.susanoo = Reflect.num(Reflect.of(v, "if_susanoo"));
        s.senin = Reflect.num(Reflect.of(v, "senin_mode"));
        s.gates = Reflect.num(Reflect.of(v, "eight_gates"));
        s.ninetails = Reflect.num(Reflect.of(v, "if_ninetails"));
        s.kamui = Reflect.num(Reflect.of(v, "if_kamui_intangible"));

        Object[] id = {p.getUUID()};
        Class<?>[] uuid = {UUID.class};
        Object eyes = Reflect.call("com.uchihaultimate.eyes.ClientEyeCache", null, "get", uuid, id);
        // Base B (Partes 1 e 5): outro pacote, classe PlayerEyes, sem activeEye/blindMask
        if (eyes == null) eyes = Reflect.call("com.edotensei.eyes.ClientEyeCache", null, "get", uuid, id);
        if (eyes != null) {
            s.leftEye = eye(Reflect.of(eyes, "left"));
            s.rightEye = eye(Reflect.of(eyes, "right"));
            s.activeEye = text(Reflect.of(eyes, "activeEye"));
            s.blind = (int) Reflect.num(Reflect.of(eyes, "blindMask"));
        }

        s.rinneganFlag = Reflect.num(Reflect.field(PATHS, "rinnegan")) > 0;
        s.gaki = Reflect.num(Reflect.field(PATHS, "gaki")) > 0;
        s.bodies = Reflect.num(Reflect.field(PATHS, "bodies")) > 0;
        if (Reflect.field(PATHS, "COOLDOWNS") instanceof int[] c) {
            s.cooldowns = c.clone();
            s.technique = (int) Reflect.num(Reflect.field(PATHS, "selected"));
        }
        if (Reflect.hidden("dev.rinneganpaths.ClientEvents", "selected") instanceof Integer i) s.bundled = i;

        s.clan = text(Reflect.field(CLANS, "clan"));
        s.mission = text(Reflect.field(CLANS, "mission"));
        s.grade = (int) Reflect.num(Reflect.field(CLANS, "grade"));
        s.rep = (int) Reflect.num(Reflect.field(CLANS, "rep"));
        s.progress = (int) Reflect.num(Reflect.field(CLANS, "progress"));
        s.goal = (int) Reflect.num(Reflect.field(CLANS, "goal"));
        s.revProgress = (int) Reflect.num(Reflect.field(CLANS, "revProgress"));
        s.revGoal = (int) Reflect.num(Reflect.field(CLANS, "revGoal"));
        s.revolt = Reflect.num(Reflect.field(CLANS, "revolt")) > 0;
        s.traitor = Reflect.num(Reflect.field(CLANS, "traitor")) > 0;
        return s;
    }

    private static String text(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String eye(Object eye) {
        Object type = Reflect.of(eye, "type");
        if (type == null) return "";
        String owner = text(Reflect.of(eye, "owner"));
        return text(Reflect.of(type, "id")) + (owner.isEmpty() ? "" : " (" + owner + ")");
    }

    Component techniqueName() {
        Class<?> c = Reflect.type("br.com.narutoto.rinnegan.core.Technique");
        if (c == null || technique < 0 || technique >= c.getEnumConstants().length) return null;
        Object key = Reflect.of(c.getEnumConstants()[technique], "key");
        return Component.translatable("technique.narutoto_rinnegan." + key);
    }

    Component repTitle() {
        Object o = Reflect.call("com.narutotoaddon.clanexpansion.clan.ClanService", null, "repTitle", new Class<?>[]{int.class}, rep);
        return o instanceof Component n ? n : Component.empty();
    }

    /** Nome do Caminho selecionado na versao embutida no uchiha_ultimate. */
    Component bundledName() {
        Object ids = Reflect.field("dev.rinneganpaths.Abilities", "IDS");
        return ids instanceof String[] a && bundled >= 0 && bundled < a.length
                ? Component.translatable("ability.rinnegan_paths." + a[bundled]) : null;
    }

    Component gradeName() {
        Object g = Reflect.call("com.narutotoaddon.clanexpansion.clan.ClanGrade", null, "byLevel", new Class<?>[]{int.class}, grade);
        Object name = g == null ? null : Reflect.call(null, g, "display", new Class<?>[0]);
        return name instanceof Component n ? n : Component.literal(String.valueOf(grade));
    }

    /** Caminho e custo da tecnica selecionada (o que a HUD da Parte 4 mostrava). */
    Component techniqueInfo() {
        Class<?> c = Reflect.type("br.com.narutoto.rinnegan.core.Technique");
        if (c == null || technique < 0 || technique >= c.getEnumConstants().length) return null;
        Object t = c.getEnumConstants()[technique];
        Object path = Reflect.of(Reflect.of(t, "path"), "key");
        boolean nativeTech = Reflect.num(Reflect.of(t, "nativeManaged")) > 0;
        return Component.translatable("path.narutoto_rinnegan." + path)
                .append(nativeTech ? " - Narutoto" : " - " + (int) Reflect.num(Reflect.of(t, "cost")) + " chakra");
    }

    Component clanName() {
        Object found = Reflect.call("com.narutotoaddon.clanexpansion.clan.Clan", null, "byId", new Class<?>[]{String.class}, clan);
        Object name = found == null ? null : Reflect.call(null, found, "displayName", new Class<?>[0]);
        return name instanceof Component n ? n : Component.literal(clan);
    }
}
