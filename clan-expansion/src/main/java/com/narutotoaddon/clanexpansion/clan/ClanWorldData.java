package com.narutotoaddon.clanexpansion.clan;

import com.narutotoaddon.clanexpansion.ClanExpansionMod;
import com.narutotoaddon.clanexpansion.world.DistrictRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Estado global persistido: lideres, posicao dos clas diante de Konoha, revoltas e bairros. */
public class ClanWorldData extends SavedData {
    private static final String NAME = ClanExpansionMod.MODID;

    public static class State {
        public UUID leader;
        public String leaderName = "";
        public int konohaStanding;
        public boolean hostile;
        public final List<String> history = new ArrayList<>();
        public boolean revoltActive;
        public boolean revoltDone;
        public UUID revoltLeader;
        public int revoltProgress;
        public final Set<UUID> participants = new HashSet<>();
        public final Map<UUID, Integer> contributions = new HashMap<>();

        public void addHistory(long day, String key, String... args) {
            StringBuilder sb = new StringBuilder().append(day).append('|').append(key);
            for (String a : args) sb.append('|').append(a == null ? "" : a.replace('|', '/'));
            history.add(sb.toString());
            while (history.size() > 100) history.remove(0);
        }
    }

    public final Map<Clan, State> states = new EnumMap<>(Clan.class);
    public final List<DistrictRecord> districts = new ArrayList<>();
    /** Bairros planejados ainda nao construidos (persistidos para sobreviver a reinicios). */
    public final List<DistrictRecord> pending = new ArrayList<>();
    public final Set<Long> villagesDone = new HashSet<>();

    public ClanWorldData() {
        for (Clan c : Clan.values()) states.put(c, new State());
    }

    public State state(Clan clan) {
        return states.get(clan);
    }

    public static ClanWorldData get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(ClanWorldData::load, ClanWorldData::new, NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag st = new CompoundTag();
        for (Clan c : Clan.values()) {
            State s = states.get(c);
            CompoundTag t = new CompoundTag();
            if (s.leader != null) t.putUUID("leader", s.leader);
            t.putString("leaderName", s.leaderName);
            t.putInt("standing", s.konohaStanding);
            t.putBoolean("hostile", s.hostile);
            ListTag h = new ListTag();
            for (String e : s.history) h.add(StringTag.valueOf(e));
            t.put("history", h);
            t.putBoolean("revoltActive", s.revoltActive);
            t.putBoolean("revoltDone", s.revoltDone);
            if (s.revoltLeader != null) t.putUUID("revoltLeader", s.revoltLeader);
            t.putInt("revoltProgress", s.revoltProgress);
            ListTag p = new ListTag();
            for (UUID u : s.participants) {
                CompoundTag e = new CompoundTag();
                e.putUUID("id", u);
                p.add(e);
            }
            t.put("participants", p);
            ListTag co = new ListTag();
            for (Map.Entry<UUID, Integer> en : s.contributions.entrySet()) {
                CompoundTag e = new CompoundTag();
                e.putUUID("id", en.getKey());
                e.putInt("n", en.getValue());
                co.add(e);
            }
            t.put("contributions", co);
            st.put(c.id, t);
        }
        tag.put("states", st);
        ListTag d = new ListTag();
        for (DistrictRecord r : districts) d.add(r.save());
        tag.put("districts", d);
        ListTag pend = new ListTag();
        for (DistrictRecord r : pending) pend.add(r.save());
        tag.put("pending", pend);
        long[] vd = new long[villagesDone.size()];
        int i = 0;
        for (Long l : villagesDone) vd[i++] = l;
        tag.put("villages", new LongArrayTag(vd));
        return tag;
    }

    public static ClanWorldData load(CompoundTag tag) {
        ClanWorldData data = new ClanWorldData();
        CompoundTag st = tag.getCompound("states");
        for (Clan c : Clan.values()) {
            if (!st.contains(c.id)) continue;
            CompoundTag t = st.getCompound(c.id);
            State s = data.states.get(c);
            if (t.hasUUID("leader")) s.leader = t.getUUID("leader");
            s.leaderName = t.getString("leaderName");
            s.konohaStanding = t.getInt("standing");
            s.hostile = t.getBoolean("hostile");
            ListTag h = t.getList("history", Tag.TAG_STRING);
            for (int i = 0; i < h.size(); i++) s.history.add(h.getString(i));
            s.revoltActive = t.getBoolean("revoltActive");
            s.revoltDone = t.getBoolean("revoltDone");
            if (t.hasUUID("revoltLeader")) s.revoltLeader = t.getUUID("revoltLeader");
            s.revoltProgress = t.getInt("revoltProgress");
            ListTag p = t.getList("participants", Tag.TAG_COMPOUND);
            for (int i = 0; i < p.size(); i++) s.participants.add(p.getCompound(i).getUUID("id"));
            ListTag co = t.getList("contributions", Tag.TAG_COMPOUND);
            for (int i = 0; i < co.size(); i++) {
                CompoundTag e = co.getCompound(i);
                s.contributions.put(e.getUUID("id"), e.getInt("n"));
            }
        }
        ListTag d = tag.getList("districts", Tag.TAG_COMPOUND);
        for (int i = 0; i < d.size(); i++) {
            DistrictRecord r = DistrictRecord.load(d.getCompound(i));
            if (r != null) data.districts.add(r);
        }
        ListTag pend = tag.getList("pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < pend.size(); i++) {
            DistrictRecord r = DistrictRecord.load(pend.getCompound(i));
            if (r != null) data.pending.add(r);
        }
        for (long l : tag.getLongArray("villages")) data.villagesDone.add(l);
        return data;
    }
}
