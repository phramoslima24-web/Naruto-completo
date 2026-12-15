package br.nwar.core;

import java.util.*;

public class War {
    public enum Status { ACTIVE, ENDED }
    public enum Result { NONE, VICTORY_A, VICTORY_B, PEACE, DRAW, CANCELLED }

    public static class Participant {
        public String village = "";
        public String name = "";
        public boolean enrolled = true;
        public boolean banned = false;
        public int points, npcPoints, playerKills, npcKills, deaths;
    }

    public int id;
    public String attacker = "", defender = "";
    public final Set<String> sideA = new LinkedHashSet<>(), sideB = new LinkedHashSet<>();
    public long declaredAt, activeAt, endedAt;
    public int goal, scoreA, scoreB;
    public Status status = Status.ACTIVE;
    public Result result = Result.NONE;
    public final Map<UUID, Participant> participants = new LinkedHashMap<>();

    public boolean involves(String village) { return sideA.contains(village) || sideB.contains(village); }
    /** 1 = lado atacante, -1 = lado defensor, 0 = fora. */
    public int side(String village) { return sideA.contains(village) ? 1 : sideB.contains(village) ? -1 : 0; }
    public boolean enemies(String a, String b) { return side(a) * side(b) == -1; }
    public boolean preparing(long now) { return status == Status.ACTIVE && now < activeAt; }
}
