package com.narutotoaddon.clanexpansion.client;

import net.minecraft.nbt.CompoundTag;

/** Copia local (somente leitura) do estado de cla enviado pelo servidor. */
public final class ClientClanData {
    public static String clan = "";
    public static int grade;
    public static int rep;
    public static String mission = "";
    public static int progress;
    public static int goal;
    public static boolean traitor;
    public static boolean leader;
    public static boolean hostile;
    public static boolean revolt;
    public static int revProgress;
    public static int revGoal;

    private ClientClanData() {}

    public static void apply(CompoundTag t) {
        clan = t.getString("clan");
        grade = t.getInt("grade");
        rep = t.getInt("rep");
        mission = t.getString("mission");
        progress = t.getInt("progress");
        goal = t.getInt("goal");
        traitor = t.getBoolean("traitor");
        leader = t.getBoolean("leader");
        hostile = t.getBoolean("hostile");
        revolt = t.getBoolean("revolt");
        revProgress = t.getInt("revProgress");
        revGoal = t.getInt("revGoal");
    }
}
