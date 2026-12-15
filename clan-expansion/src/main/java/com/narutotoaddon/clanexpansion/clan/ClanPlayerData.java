package com.narutotoaddon.clanexpansion.clan;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dados do addon por jogador (capability propria, separada das variaveis do NarutoTo). */
public class ClanPlayerData {
    public static final int MAX_HISTORY = 60;

    public String clanId = "";
    public boolean elder;
    public int reputation;
    public String activeMission = "";
    public int progress;
    public boolean traitor;
    public String traitorClan = "";
    public boolean exterminationDone;
    public int lastGrade = -1;
    public int missionsCompleted;
    public long trainReadyAt;
    public final Map<String, Integer> completed = new HashMap<>();
    public final Map<String, Long> cooldowns = new HashMap<>();
    /** Historico comum (limitado). Formato: "dia|chave|arg1|arg2". */
    public final List<String> history = new ArrayList<>();
    /** Historico permanente (traicao etc.), nunca apagado. */
    public final List<String> permanent = new ArrayList<>();

    public Clan clan() {
        return Clan.byId(clanId);
    }

    public void addHistory(long day, boolean isPermanent, String key, String... args) {
        StringBuilder sb = new StringBuilder().append(day).append('|').append(key);
        for (String a : args) sb.append('|').append(a == null ? "" : a.replace('|', '/'));
        if (isPermanent) {
            permanent.add(sb.toString());
        } else {
            history.add(sb.toString());
            while (history.size() > MAX_HISTORY) history.remove(0);
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("clan", clanId);
        t.putBoolean("elder", elder);
        t.putInt("rep", reputation);
        t.putString("mission", activeMission);
        t.putInt("progress", progress);
        t.putBoolean("traitor", traitor);
        t.putString("traitorClan", traitorClan);
        t.putBoolean("extermination", exterminationDone);
        t.putInt("lastGrade", lastGrade);
        t.putInt("missionsCompleted", missionsCompleted);
        t.putLong("trainReadyAt", trainReadyAt);
        CompoundTag c = new CompoundTag();
        completed.forEach(c::putInt);
        t.put("completed", c);
        CompoundTag cd = new CompoundTag();
        cooldowns.forEach(cd::putLong);
        t.put("cooldowns", cd);
        t.put("history", toList(history));
        t.put("permanent", toList(permanent));
        return t;
    }

    public void load(CompoundTag t) {
        clanId = t.getString("clan");
        elder = t.getBoolean("elder");
        reputation = t.getInt("rep");
        activeMission = t.getString("mission");
        progress = t.getInt("progress");
        traitor = t.getBoolean("traitor");
        traitorClan = t.getString("traitorClan");
        exterminationDone = t.getBoolean("extermination");
        lastGrade = t.contains("lastGrade") ? t.getInt("lastGrade") : -1;
        missionsCompleted = t.getInt("missionsCompleted");
        trainReadyAt = t.getLong("trainReadyAt");
        completed.clear();
        CompoundTag c = t.getCompound("completed");
        for (String k : c.getAllKeys()) completed.put(k, c.getInt(k));
        cooldowns.clear();
        CompoundTag cd = t.getCompound("cooldowns");
        for (String k : cd.getAllKeys()) cooldowns.put(k, cd.getLong(k));
        fromList(t.getList("history", Tag.TAG_STRING), history);
        fromList(t.getList("permanent", Tag.TAG_STRING), permanent);
    }

    private static ListTag toList(List<String> src) {
        ListTag l = new ListTag();
        for (String s : src) l.add(StringTag.valueOf(s));
        return l;
    }

    private static void fromList(ListTag l, List<String> dst) {
        dst.clear();
        for (int i = 0; i < l.size(); i++) dst.add(l.getString(i));
    }
}
