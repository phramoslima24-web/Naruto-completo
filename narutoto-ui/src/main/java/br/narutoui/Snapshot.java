package br.narutoui;

/** Dados lidos num tick. Sem classes do Minecraft, para a logica poder ser testada isoladamente. */
class Snapshot {
    /** Valores de if_sharigan no Narutoto 0.4.1. */
    static final int SHARINGAN = 1, MANGEKYOU = 2, ETERNAL = 3, RINNEGAN = 4;

    int form;
    double chakra, chakraMax, byakugan, susanoo, senin, gates, ninetails, kamui;
    boolean rinneganFlag, gaki, bodies;
    String leftEye = "", rightEye = "", activeEye = "";
    int blind, technique = -1;
    int[] cooldowns = new int[0];
    String clan = "", mission = "";
    int grade, rep, progress, goal, revProgress, revGoal;
    boolean revolt, traitor;

    boolean rinnegan() {
        return form == RINNEGAN || rinneganFlag;
    }

    boolean sharingan() {
        return form >= SHARINGAN && form <= ETERNAL;
    }
}
