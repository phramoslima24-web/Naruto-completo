package br.narutoui;

import java.util.ArrayList;
import java.util.List;

/** Compara dois ticks e devolve cada ativacao/desativacao uma unica vez. */
final class Transitions {
    enum Group { DOJUTSU, MODOS, KAMUI, CAMINHOS, AVISO }

    enum Event {
        SHARINGAN_ON(Group.DOJUTSU), BYAKUGAN_ON(Group.DOJUTSU), RINNEGAN_ON(Group.DOJUTSU),
        DOJUTSU_OFF(Group.DOJUTSU), EYES_CHANGED(Group.DOJUTSU),
        SENIN_ON(Group.MODOS), GATES_UP(Group.MODOS), NINETAILS_ON(Group.MODOS), SUSANOO_UP(Group.MODOS),
        MODE_OFF(Group.MODOS),
        KAMUI_ON(Group.KAMUI), KAMUI_OFF(Group.KAMUI),
        TECHNIQUE_USED(Group.CAMINHOS),
        NOTICE(Group.AVISO);

        final Group group;

        Event(Group group) {
            this.group = group;
        }
    }

    static List<Event> between(Snapshot old, Snapshot now) {
        List<Event> out = new ArrayList<>();
        if (now.sharingan() && (!old.sharingan() || now.form > old.form)) out.add(Event.SHARINGAN_ON);
        if (now.rinnegan() && !old.rinnegan()) out.add(Event.RINNEGAN_ON);
        if (now.byakugan > 0 && old.byakugan <= 0) out.add(Event.BYAKUGAN_ON);
        if (old.sharingan() && !now.sharingan() && !now.rinnegan() || old.rinnegan() && !now.rinnegan()
                || old.byakugan > 0 && now.byakugan <= 0) out.add(Event.DOJUTSU_OFF);
        if (!old.leftEye.isEmpty() && (!old.leftEye.equals(now.leftEye) || !old.rightEye.equals(now.rightEye)))
            out.add(Event.EYES_CHANGED);

        if (now.senin > 0 && old.senin <= 0) out.add(Event.SENIN_ON);
        if (now.gates > old.gates) out.add(Event.GATES_UP);
        if (now.ninetails > 0 && old.ninetails <= 0) out.add(Event.NINETAILS_ON);
        if (now.susanoo > old.susanoo) out.add(Event.SUSANOO_UP);
        if (off(old.senin, now.senin) || off(old.gates, now.gates) || off(old.ninetails, now.ninetails)
                || off(old.susanoo, now.susanoo)) out.add(Event.MODE_OFF);

        if (now.kamui > 0 && old.kamui <= 0) out.add(Event.KAMUI_ON);
        if (off(old.kamui, now.kamui)) out.add(Event.KAMUI_OFF);

        for (int i = 0; i < Math.min(old.cooldowns.length, now.cooldowns.length); i++) {
            if (old.cooldowns[i] == 0 && now.cooldowns[i] > 0) {
                out.add(Event.TECHNIQUE_USED);
                break;
            }
        }
        if (!old.mission.isEmpty() && !old.mission.equals(now.mission)
                || now.revolt && !old.revolt || now.traitor && !old.traitor) out.add(Event.NOTICE);
        return out;
    }

    private static boolean off(double before, double after) {
        return before > 0 && after <= 0;
    }

    private Transitions() {}
}
