package br.narutoui;

import br.narutoui.Transitions.Event;
import java.util.List;

public class Testes {
    static int ok, fail;

    static void check(String name, boolean condition) {
        if (condition) ok++;
        else { fail++; System.out.println("FALHOU: " + name); }
    }

    static Snapshot s(java.util.function.Consumer<Snapshot> c) {
        Snapshot x = new Snapshot();
        c.accept(x);
        return x;
    }

    static void expect(String name, Snapshot a, Snapshot b, Event... events) {
        List<Event> got = Transitions.between(a, b);
        check(name + " -> " + got, got.equals(List.of(events)));
        check(name + " nao repete", Transitions.between(b, b).isEmpty());
    }

    public static void main(String[] args) {
        Snapshot none = new Snapshot();
        expect("sharingan liga", none, s(x -> x.form = 1), Event.SHARINGAN_ON);
        expect("sobe para mangekyou", s(x -> x.form = 1), s(x -> x.form = 2), Event.SHARINGAN_ON);
        expect("sharingan desliga", s(x -> x.form = 2), none, Event.DOJUTSU_OFF);
        expect("rinnegan liga sem efeito de sharingan", none, s(x -> x.form = 4), Event.RINNEGAN_ON);
        expect("sharingan vira rinnegan", s(x -> x.form = 1), s(x -> x.form = 4), Event.RINNEGAN_ON);
        expect("rinnegan desliga", s(x -> x.form = 4), none, Event.DOJUTSU_OFF);
        expect("flag + forma do rinnegan", s(x -> x.form = 4), s(x -> { x.form = 4; x.rinneganFlag = true; }));
        expect("byakugan liga", none, s(x -> x.byakugan = 1), Event.BYAKUGAN_ON);
        expect("byakugan desliga", s(x -> x.byakugan = 1), none, Event.DOJUTSU_OFF);
        expect("susanoo sobe", s(x -> x.susanoo = 1), s(x -> x.susanoo = 2), Event.SUSANOO_UP);
        expect("susanoo desliga", s(x -> x.susanoo = 2), none, Event.MODE_OFF);
        expect("senin liga", none, s(x -> x.senin = 1), Event.SENIN_ON);
        expect("portoes sobem", s(x -> x.gates = 1), s(x -> x.gates = 2), Event.GATES_UP);
        expect("biju desliga", s(x -> x.ninetails = 1), none, Event.MODE_OFF);
        expect("kamui liga", none, s(x -> x.kamui = 1), Event.KAMUI_ON);
        expect("kamui desliga", s(x -> x.kamui = 1), none, Event.KAMUI_OFF);
        expect("tecnica usada", s(x -> x.cooldowns = new int[]{0, 0}), s(x -> x.cooldowns = new int[]{40, 30}), Event.TECHNIQUE_USED);
        expect("transplante", s(x -> { x.leftEye = "normal"; x.rightEye = "normal"; }),
                s(x -> { x.leftEye = "sharingan"; x.rightEye = "normal"; }), Event.EYES_CHANGED);
        expect("primeira sincronia dos olhos", none, s(x -> x.leftEye = "normal"));
        expect("missao concluida", s(x -> x.mission = "m"), none, Event.NOTICE);

        int items = 20;
        for (int w = 160; w <= 960; w += 10) {
            for (int h = 120; h <= 540; h += 10) {
                Layout l = Layout.of(w, h, items);
                boolean fits = l.pages() * l.perPage() >= items;
                for (int i = 0; i < items; i++) {
                    int x = l.x(w, i), y = l.y(i);
                    fits &= x >= 0 && x + l.width() <= w && y >= Layout.TOP && y + 18 <= h - 22;
                    for (int j = i + 1; j < items; j++)
                        if (i / l.perPage() == j / l.perPage())
                            fits &= y != l.y(j) || Math.abs(x - l.x(w, j)) >= l.width();
                }
                check("layout " + w + "x" + h, fits);
            }
        }
        System.out.println(ok + " ok, " + fail + " falhas");
        System.exit(fail == 0 ? 0 : 1);
    }
}
