package br.nwar.core;

public class Settings {
    public long preparationMs = 2 * 60_000L;
    public long maxWarMs = 120 * 60_000L;
    public long proposalMs = 10 * 60_000L;
    public long warCooldownMs = 30 * 60_000L;
    public long allianceBreakMs = 10 * 60_000L;
    public long repeatKillMs = 5 * 60_000L;
    public int goal = 200;
    public int pointsPlayer = 10;
    public int pointsKage = 30;
    public int pointsGenin = 2;
    public int pointsChunin = 4;
    public int pointsJonin = 7;
    public int pointsAnbu = 10;
    public int npcPointCap = 100;
    /** Guerras encerradas mantidas no histórico (as mais antigas são descartadas). */
    public int maxEndedWars = 100;
    /** Pontos mínimos para receber qualquer recompensa ao fim da guerra. */
    public int minRewardPoints = 10;
}
