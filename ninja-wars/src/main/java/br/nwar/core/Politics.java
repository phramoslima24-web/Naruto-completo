package br.nwar.core;

import java.io.*;
import java.util.*;

/** Todas as regras de Kages, diplomacia e guerras. Não depende do Minecraft. */
public class Politics {
    public static final class Kage {
        public UUID id; public String name; public long since;
        Kage(UUID id, String name, long since) { this.id = id; this.name = name; this.since = since; }
    }
    public record Proposal(String type, String from, String to, long expires) {}
    public static final class Reward { public int xp, money; }
    /** Ninja mobilizado (entidade temporária): guerra e vila de origem. Persistido para evitar duplicação. */
    public record Mobilized(int war, String village) {}

    public static final String ALLIANCE = "alliance", PEACE = "peace";

    public final Settings cfg;
    public final Map<String, Kage> kages = new LinkedHashMap<>();
    public final Set<String> alliances = new LinkedHashSet<>(), rivalries = new LinkedHashSet<>();
    public final List<Proposal> proposals = new ArrayList<>();
    public final List<War> wars = new ArrayList<>();
    public final List<String[]> log = new ArrayList<>(); // {tempo, chave, a, b}
    public final Map<String, Long> cooldowns = new HashMap<>();
    public final Map<UUID, Reward> pending = new LinkedHashMap<>();
    public final Map<UUID, Mobilized> mobilized = new LinkedHashMap<>();
    private final Map<String, Long> recentKills = new HashMap<>();
    private static final int FORMAT = 2;
    private final List<Msg> outbox = new ArrayList<>();
    private int nextWarId = 1;
    public boolean dirty;

    public Politics(Settings cfg) { this.cfg = cfg; }

    public List<Msg> drain() { List<Msg> l = new ArrayList<>(outbox); outbox.clear(); return l; }

    private static Msg err(String key, Object... a) { return new Msg("nwar.error." + key, a); }
    public static String pair(String a, String b) { return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a; }
    public boolean allied(String a, String b) { return alliances.contains(pair(a, b)); }
    public boolean rivals(String a, String b) { return rivalries.contains(pair(a, b)); }

    public Set<String> alliesOf(String village) {
        Set<String> out = new LinkedHashSet<>();
        for (Village v : Village.all()) if (!v.id().equals(village) && allied(village, v.id())) out.add(v.id());
        return out;
    }
    public Set<String> rivalsOf(String village) {
        Set<String> out = new LinkedHashSet<>();
        for (Village v : Village.all()) if (!v.id().equals(village) && rivals(village, v.id())) out.add(v.id());
        return out;
    }
    /** Milissegundos restantes da trégua da vila (0 = livre para declarar guerra). */
    public long truceLeft(String village, long now) { return cooldownLeft("war:" + village, now); }

    public War activeWar(String village) {
        for (War w : wars) if (w.status == War.Status.ACTIVE && w.involves(village)) return w;
        return null;
    }
    public War war(int id) {
        for (War w : wars) if (w.id == id) return w;
        return null;
    }

    private void record(long now, String key, String a, String b) {
        log.add(new String[]{Long.toString(now), key, a, b});
        if (log.size() > 500) log.remove(0);
        dirty = true;
    }
    private void announce(String key, Object... args) { outbox.add(new Msg("nwar.news." + key, args)); }

    // ---------------- Kages ----------------

    public boolean isKage(UUID player, String village) {
        Kage k = kages.get(village);
        return k != null && k.id.equals(player);
    }

    /** Retorna null em caso de sucesso. A permissão (OP ou Kage atual) é verificada por quem chama. */
    public Msg appoint(String village, String targetVillage, UUID target, String name, long now) {
        if (!Village.exists(village)) return err("unknown_village");
        if (!village.equals(targetVillage)) return err("not_member", name, Msg.v(village));
        if (isKage(target, village)) return err("already_kage", name);
        Kage old = kages.get(village);
        if (old != null) {
            record(now, "kage_removed", village, old.name);
            announce("kage_removed", old.name, Msg.v(village));
        }
        // quem ainda constava como Kage de outra vila (mudou de vila) perde aquele cargo
        for (String other : new ArrayList<>(kages.keySet()))
            if (!other.equals(village) && kages.get(other).id.equals(target)) removeKage(other, now);
        kages.put(village, new Kage(target, name, now));
        record(now, "kage_appointed", village, name);
        announce("kage_appointed", name, Msg.v(village));
        return null;
    }

    public Msg removeKage(String village, long now) {
        Kage k = kages.remove(village);
        if (k == null) return err("no_kage", Msg.v(village));
        record(now, "kage_removed", village, k.name);
        announce("kage_removed", k.name, Msg.v(village));
        return null;
    }

    /** Chamado quando a vila de um jogador é conhecida: quem mudou de vila perde o cargo. */
    public void checkMember(UUID player, String village, long now) {
        for (String v : new ArrayList<>(kages.keySet()))
            if (kages.get(v).id.equals(player) && !v.equals(village)) removeKage(v, now);
    }

    // ---------------- Alianças e rivalidades ----------------

    private Msg checkPair(String a, String b) {
        if (!Village.exists(a) || !Village.exists(b)) return err("unknown_village");
        if (a.equals(b)) return err("same_village");
        return null;
    }

    private Proposal findProposal(String type, String from, String to, long now) {
        proposals.removeIf(p -> p.expires() < now);
        for (Proposal p : proposals)
            if (p.type().equals(type) && p.from().equals(from) && p.to().equals(to)) return p;
        return null;
    }

    private boolean atWarWithEachOther(String a, String b) {
        War w = activeWar(a);
        return w != null && w.enemies(a, b);
    }

    public Msg proposeAlliance(String from, String to, long now) {
        Msg e = checkPair(from, to);
        if (e != null) return e;
        if (allied(from, to)) return err("already_allied");
        if (atWarWithEachOther(from, to)) return err("at_war");
        if (findProposal(ALLIANCE, from, to, now) != null || findProposal(ALLIANCE, to, from, now) != null)
            return err("already_proposed");
        proposals.add(new Proposal(ALLIANCE, from, to, now + cfg.proposalMs));
        dirty = true;
        announce("alliance_proposed", Msg.v(from), Msg.v(to));
        return null;
    }

    public Msg proposePeace(String from, String to, long now) {
        Msg e = checkPair(from, to);
        if (e != null) return e;
        War w = leaderWar(from, to);
        if (w == null) return err("not_leaders");
        if (findProposal(PEACE, from, to, now) != null || findProposal(PEACE, to, from, now) != null)
            return err("already_proposed");
        proposals.add(new Proposal(PEACE, from, to, now + cfg.proposalMs));
        dirty = true;
        announce("peace_proposed", Msg.v(from), Msg.v(to));
        return null;
    }

    private War leaderWar(String a, String b) {
        War w = activeWar(a);
        if (w == null) return null;
        boolean ok = (w.attacker.equals(a) && w.defender.equals(b)) || (w.attacker.equals(b) && w.defender.equals(a));
        return ok ? w : null;
    }

    public Msg answer(String type, String from, String to, boolean accept, long now) {
        Proposal p = findProposal(type, from, to, now);
        if (p == null) return err("no_proposal");
        if (accept && type.equals(ALLIANCE) && atWarWithEachOther(from, to)) return err("at_war");
        if (accept && type.equals(PEACE) && leaderWar(from, to) == null) {
            proposals.remove(p); // a guerra já acabou: a proposta perdeu o sentido
            dirty = true;
            return err("not_leaders");
        }
        proposals.remove(p);
        dirty = true;
        if (accept && type.equals(ALLIANCE) && allied(from, to)) return err("already_allied");
        if (!accept) {
            announce(type + "_rejected", Msg.v(to), Msg.v(from));
            return null;
        }
        if (type.equals(ALLIANCE)) {
            alliances.add(pair(from, to));
            rivalries.remove(pair(from, to));
            record(now, "alliance", from, to);
            announce("alliance_formed", Msg.v(from), Msg.v(to));
        } else {
            War w = leaderWar(from, to);
            if (w == null) return err("not_leaders");
            finish(w, War.Result.PEACE, now);
        }
        return null;
    }

    public Msg endAlliance(String a, String b, long now) {
        if (!alliances.remove(pair(a, b))) return err("not_allied");
        cooldowns.put("ally:" + pair(a, b), now + cfg.allianceBreakMs);
        record(now, "alliance_ended", a, b);
        announce("alliance_ended", Msg.v(a), Msg.v(b));
        // apoiadores só permanecem enquanto aliados do líder do seu lado
        for (War w : wars) {
            if (w.status != War.Status.ACTIVE) continue;
            for (String s : new String[]{a, b}) {
                String other = s.equals(a) ? b : a;
                boolean supportsOther = (w.attacker.equals(other) && w.sideA.contains(s))
                        || (w.defender.equals(other) && w.sideB.contains(s));
                if (supportsOther) {
                    w.sideA.remove(s);
                    w.sideB.remove(s);
                    w.participants.values().forEach(m -> { if (m.village.equals(s)) m.enrolled = false; });
                    mobilized.values().removeIf(m -> m.war() == w.id && m.village().equals(s));
                    announce("support_left", Msg.v(s), w.id);
                }
            }
        }
        return null;
    }

    public Msg declareRivalry(String a, String b, long now) {
        Msg e = checkPair(a, b);
        if (e != null) return e;
        if (allied(a, b)) return err("allied");
        if (!rivalries.add(pair(a, b))) return err("already_rivals");
        record(now, "rivalry", a, b);
        announce("rivalry", Msg.v(a), Msg.v(b));
        return null;
    }

    public Msg endRivalry(String a, String b, long now) {
        if (!rivalries.remove(pair(a, b))) return err("not_rivals");
        record(now, "rivalry_ended", a, b);
        announce("rivalry_ended", Msg.v(a), Msg.v(b));
        return null;
    }

    // ---------------- Guerras ----------------

    private long cooldownLeft(String key, long now) { return Math.max(0, cooldowns.getOrDefault(key, 0L) - now); }

    public Msg declareWar(String attacker, String defender, long now) {
        Msg e = checkPair(attacker, defender);
        if (e != null) return e;
        if (allied(attacker, defender)) return err("allied");
        if (activeWar(attacker) != null) return err("busy", Msg.v(attacker));
        if (activeWar(defender) != null) return err("busy", Msg.v(defender));
        long left = Math.max(cooldownLeft("war:" + attacker, now), cooldownLeft("ally:" + pair(attacker, defender), now));
        if (left > 0) return err("cooldown", left / 60_000 + 1);
        War w = new War();
        w.id = nextWarId++;
        w.attacker = attacker;
        w.defender = defender;
        w.sideA.add(attacker);
        w.sideB.add(defender);
        w.declaredAt = now;
        w.activeAt = now + cfg.preparationMs;
        w.goal = cfg.goal;
        wars.add(w);
        proposals.removeIf(p -> p.type().equals(ALLIANCE)
                && pair(p.from(), p.to()).equals(pair(attacker, defender)));
        record(now, "war_declared", attacker, defender);
        announce("war_declared", Msg.v(attacker), Msg.v(defender), w.id, cfg.preparationMs / 1000);
        return null;
    }

    public Msg support(String village, String ally, long now) {
        Msg e = checkPair(village, ally);
        if (e != null) return e;
        if (!allied(village, ally)) return err("not_allied");
        if (activeWar(village) != null) return err("busy", Msg.v(village));
        War w = activeWar(ally);
        if (w == null || !(w.attacker.equals(ally) || w.defender.equals(ally))) return err("not_leaders");
        Set<String> enemy = w.side(ally) == 1 ? w.sideB : w.sideA;
        for (String s : enemy) if (allied(village, s)) return err("allied");
        (w.side(ally) == 1 ? w.sideA : w.sideB).add(village);
        record(now, "war_support", village, ally);
        announce("war_support", Msg.v(village), Msg.v(ally), w.id);
        return null;
    }

    public Msg surrender(String village, long now) {
        War w = activeWar(village);
        if (w == null) return err("no_war");
        boolean attacker = w.attacker.equals(village);
        if (!attacker && !w.defender.equals(village)) return err("not_leaders");
        String other = attacker ? w.defender : w.attacker;
        record(now, "war_surrender", village, other);
        announce("war_surrender", Msg.v(village), Msg.v(other), w.id);
        finish(w, attacker ? War.Result.VICTORY_B : War.Result.VICTORY_A, now);
        return null;
    }

    public Msg cancel(int id, long now) {
        War w = war(id);
        if (w == null || w.status != War.Status.ACTIVE) return err("no_war");
        finish(w, War.Result.CANCELLED, now);
        return null;
    }

    public void tick(long now) {
        for (War w : new ArrayList<>(wars)) { // cópia: finish() pode descartar guerras antigas
            if (w.status != War.Status.ACTIVE || now < w.activeAt + cfg.maxWarMs) continue;
            finish(w, w.scoreA > w.scoreB ? War.Result.VICTORY_A
                    : w.scoreB > w.scoreA ? War.Result.VICTORY_B : War.Result.DRAW, now);
        }
        proposals.removeIf(p -> p.expires() < now);
        if (cooldowns.values().removeIf(until -> until < now)) dirty = true;
        recentKills.values().removeIf(last -> now - last >= cfg.repeatKillMs);
    }

    private void finish(War w, War.Result result, long now) {
        w.status = War.Status.ENDED;
        w.result = result;
        w.endedAt = now;
        proposals.removeIf(p -> p.type().equals(PEACE) && w.involves(p.from()));
        recentKills.keySet().removeIf(k -> k.startsWith(w.id + ":"));
        mobilized.values().removeIf(m -> m.war() == w.id);
        if (result != War.Result.CANCELLED) {
            cooldowns.put("war:" + w.attacker, now + cfg.warCooldownMs);
            cooldowns.put("war:" + w.defender, now + cfg.warCooldownMs);
            reward(w);
        }
        if (result == War.Result.VICTORY_A || result == War.Result.VICTORY_B) {
            String win = result == War.Result.VICTORY_A ? w.attacker : w.defender;
            String lose = result == War.Result.VICTORY_A ? w.defender : w.attacker;
            cooldowns.put("war:" + lose, now + cfg.warCooldownMs * 2);
            rivalries.add(pair(win, lose));
            record(now, "war_won", win, lose);
            announce("war_won", Msg.v(win), Msg.v(lose), w.id);
        } else {
            String suffix = result.name().toLowerCase(Locale.ROOT);
            record(now, "war_" + suffix, w.attacker, w.defender);
            announce("war_" + suffix, Msg.v(w.attacker), Msg.v(w.defender), w.id);
        }
        trimEnded();
    }

    /** Mantém apenas as guerras encerradas mais recentes (o save não cresce para sempre). */
    private void trimEnded() {
        long excess = wars.stream().filter(x -> x.status == War.Status.ENDED).count() - Math.max(1, cfg.maxEndedWars);
        for (Iterator<War> it = wars.iterator(); it.hasNext() && excess > 0; ) {
            if (it.next().status == War.Status.ENDED) { it.remove(); excess--; }
        }
    }

    private void reward(War w) {
        for (Map.Entry<UUID, War.Participant> e : w.participants.entrySet()) {
            War.Participant p = e.getValue();
            if (p.points <= 0 || p.banned || p.points < cfg.minRewardPoints) continue;
            boolean winner = (w.result == War.Result.VICTORY_A && w.side(p.village) == 1)
                    || (w.result == War.Result.VICTORY_B && w.side(p.village) == -1);
            Reward r = pending.computeIfAbsent(e.getKey(), k -> new Reward());
            r.xp += winner ? p.points * 2 + 100 : p.points;
            r.money += winner ? p.points * 3 + 150 : p.points;
        }
    }

    // ---------------- Mobilização ----------------

    public void trackMobilized(UUID entity, int war, String village) {
        mobilized.put(entity, new Mobilized(war, village));
        dirty = true;
    }

    public void untrackMobilized(UUID entity) {
        if (mobilized.remove(entity) != null) dirty = true;
    }

    /** Ninjas mobilizados ainda vivos (carregados ou não) da vila na guerra atual dela. */
    public int mobilizedCount(String village) {
        War w = activeWar(village);
        if (w == null) return 0;
        int n = 0;
        for (Mobilized m : mobilized.values()) if (m.war() == w.id && m.village().equals(village)) n++;
        return n;
    }

    // ---------------- Participação ----------------

    public Msg join(UUID id, String name, String village, boolean byKage) {
        if (village == null) return err("no_village");
        War w = activeWar(village);
        if (w == null) return err("no_war");
        War.Participant p = w.participants.get(id);
        if (p != null) {
            if (!p.village.equals(village)) return err("changed_village");
            if (p.banned && !byKage) return err("banned");
            if (p.enrolled) return err("already_joined", name);
        } else {
            p = new War.Participant();
            p.village = village;
            w.participants.put(id, p);
        }
        p.name = name;
        p.enrolled = true;
        p.banned = false;
        dirty = true;
        return null;
    }

    public Msg leave(UUID id, String village, boolean dismissed) {
        War w = village == null ? null : activeWar(village);
        War.Participant p = w == null ? null : w.participants.get(id);
        if (p == null || !p.village.equals(village) || (!p.enrolled && !dismissed)) return err("not_participant");
        p.enrolled = false;
        p.banned |= dismissed;
        dirty = true;
        return null;
    }

    /** Participante válido: inscrito e ainda na mesma vila. */
    private War.Participant active(War w, UUID id, String village) {
        War.Participant p = w.participants.get(id);
        return p != null && p.enrolled && p.village.equals(village) ? p : null;
    }

    /** Abate de jogador. Só conta entre participantes inscritos de lados opostos. */
    public int playerKill(UUID killer, String killerVillage, UUID victim, String victimVillage, long now) {
        if (killer.equals(victim) || killerVillage == null || victimVillage == null) return 0;
        War w = activeWar(killerVillage);
        if (w == null || w.preparing(now) || !w.enemies(killerVillage, victimVillage)) return 0;
        War.Participant k = active(w, killer, killerVillage), v = active(w, victim, victimVillage);
        if (k == null || v == null) return 0;
        v.deaths++;
        dirty = true;
        String key = w.id + ":" + killer + ":" + victim;
        Long last = recentKills.get(key);
        if (last != null && now - last < cfg.repeatKillMs) return 0;
        recentKills.put(key, now);
        k.playerKills++;
        int pts = isKage(victim, victimVillage) ? cfg.pointsKage : cfg.pointsPlayer;
        score(w, k, pts, now);
        return pts;
    }

    public int npcKill(UUID killer, String killerVillage, String npcVillage, String entityId, long now) {
        if (killerVillage == null) return 0;
        War w = activeWar(killerVillage);
        if (w == null || w.preparing(now) || !w.enemies(killerVillage, npcVillage)) return 0;
        War.Participant k = active(w, killer, killerVillage);
        if (k == null) return 0;
        int pts = entityId.endsWith("_genin") ? cfg.pointsGenin : entityId.endsWith("_chunin") ? cfg.pointsChunin
                : entityId.endsWith("_jonin") ? cfg.pointsJonin : cfg.pointsAnbu;
        pts = Math.max(0, Math.min(pts, cfg.npcPointCap - k.npcPoints));
        k.npcKills++;
        k.npcPoints += pts;
        dirty = true;
        if (pts > 0) score(w, k, pts, now);
        return pts;
    }

    private void score(War w, War.Participant p, int pts, long now) {
        p.points += pts;
        boolean a = w.side(p.village) == 1;
        if (a) w.scoreA += pts; else w.scoreB += pts;
        dirty = true;
        if ((a ? w.scoreA : w.scoreB) >= w.goal) finish(w, a ? War.Result.VICTORY_A : War.Result.VICTORY_B, now);
    }

    // ---------------- Persistência ----------------

    private static void writeSet(DataOutputStream o, Collection<String> s) throws IOException {
        o.writeInt(s.size());
        for (String x : s) o.writeUTF(x);
    }
    private static void readSet(DataInputStream i, Collection<String> s) throws IOException {
        for (int n = i.readInt(); n > 0; n--) s.add(i.readUTF());
    }
    private static void writeId(DataOutputStream o, UUID u) throws IOException {
        o.writeLong(u.getMostSignificantBits());
        o.writeLong(u.getLeastSignificantBits());
    }
    private static UUID readId(DataInputStream i) throws IOException { return new UUID(i.readLong(), i.readLong()); }

    public byte[] save() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeInt(FORMAT); // versão do formato (1 = original; 2 = + abates recentes e mobilizados)
            o.writeInt(nextWarId);
            o.writeInt(kages.size());
            for (var e : kages.entrySet()) {
                o.writeUTF(e.getKey()); writeId(o, e.getValue().id);
                o.writeUTF(e.getValue().name); o.writeLong(e.getValue().since);
            }
            writeSet(o, alliances);
            writeSet(o, rivalries);
            o.writeInt(proposals.size());
            for (Proposal p : proposals) {
                o.writeUTF(p.type()); o.writeUTF(p.from()); o.writeUTF(p.to()); o.writeLong(p.expires());
            }
            o.writeInt(wars.size());
            for (War w : wars) {
                o.writeInt(w.id); o.writeUTF(w.attacker); o.writeUTF(w.defender);
                writeSet(o, w.sideA); writeSet(o, w.sideB);
                o.writeLong(w.declaredAt); o.writeLong(w.activeAt); o.writeLong(w.endedAt);
                o.writeInt(w.goal); o.writeInt(w.scoreA); o.writeInt(w.scoreB);
                o.writeUTF(w.status.name()); o.writeUTF(w.result.name());
                o.writeInt(w.participants.size());
                for (var e : w.participants.entrySet()) {
                    War.Participant p = e.getValue();
                    writeId(o, e.getKey()); o.writeUTF(p.village); o.writeUTF(p.name);
                    o.writeBoolean(p.enrolled); o.writeBoolean(p.banned);
                    o.writeInt(p.points); o.writeInt(p.npcPoints); o.writeInt(p.playerKills);
                    o.writeInt(p.npcKills); o.writeInt(p.deaths);
                }
            }
            o.writeInt(log.size());
            for (String[] l : log) for (String s : l) o.writeUTF(s);
            o.writeInt(cooldowns.size());
            for (var e : cooldowns.entrySet()) { o.writeUTF(e.getKey()); o.writeLong(e.getValue()); }
            o.writeInt(pending.size());
            for (var e : pending.entrySet()) {
                writeId(o, e.getKey()); o.writeInt(e.getValue().xp); o.writeInt(e.getValue().money);
            }
            o.writeInt(recentKills.size());
            for (var e : recentKills.entrySet()) { o.writeUTF(e.getKey()); o.writeLong(e.getValue()); }
            o.writeInt(mobilized.size());
            for (var e : mobilized.entrySet()) {
                writeId(o, e.getKey()); o.writeInt(e.getValue().war()); o.writeUTF(e.getValue().village());
            }
            o.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Politics load(byte[] data, Settings cfg) {
        Politics s = new Politics(cfg);
        if (data.length == 0) return s;
        try (DataInputStream i = new DataInputStream(new ByteArrayInputStream(data))) {
            int version = i.readInt();
            if (version < 1 || version > FORMAT) throw new IOException("Versão de dados desconhecida: " + version);
            s.nextWarId = i.readInt();
            for (int n = i.readInt(); n > 0; n--) {
                String v = i.readUTF();
                UUID id = readId(i);
                s.kages.put(v, new Kage(id, i.readUTF(), i.readLong()));
            }
            readSet(i, s.alliances);
            readSet(i, s.rivalries);
            for (int n = i.readInt(); n > 0; n--)
                s.proposals.add(new Proposal(i.readUTF(), i.readUTF(), i.readUTF(), i.readLong()));
            for (int n = i.readInt(); n > 0; n--) {
                War w = new War();
                w.id = i.readInt(); w.attacker = i.readUTF(); w.defender = i.readUTF();
                readSet(i, w.sideA); readSet(i, w.sideB);
                w.declaredAt = i.readLong(); w.activeAt = i.readLong(); w.endedAt = i.readLong();
                w.goal = i.readInt(); w.scoreA = i.readInt(); w.scoreB = i.readInt();
                w.status = War.Status.valueOf(i.readUTF()); w.result = War.Result.valueOf(i.readUTF());
                for (int m = i.readInt(); m > 0; m--) {
                    UUID id = readId(i);
                    War.Participant p = new War.Participant();
                    p.village = i.readUTF(); p.name = i.readUTF();
                    p.enrolled = i.readBoolean(); p.banned = i.readBoolean();
                    p.points = i.readInt(); p.npcPoints = i.readInt(); p.playerKills = i.readInt();
                    p.npcKills = i.readInt(); p.deaths = i.readInt();
                    w.participants.put(id, p);
                }
                s.wars.add(w);
            }
            for (int n = i.readInt(); n > 0; n--)
                s.log.add(new String[]{i.readUTF(), i.readUTF(), i.readUTF(), i.readUTF()});
            for (int n = i.readInt(); n > 0; n--) s.cooldowns.put(i.readUTF(), i.readLong());
            for (int n = i.readInt(); n > 0; n--) {
                UUID id = readId(i);
                Reward r = new Reward();
                r.xp = i.readInt(); r.money = i.readInt();
                s.pending.put(id, r);
            }
            if (version >= 2) {
                for (int n = i.readInt(); n > 0; n--) s.recentKills.put(i.readUTF(), i.readLong());
                for (int n = i.readInt(); n > 0; n--) {
                    UUID id = readId(i);
                    s.mobilized.put(id, new Mobilized(i.readInt(), i.readUTF()));
                }
            }
        } catch (IOException e) {
            // Falhar é melhor do que sobrescrever o save com um estado vazio
            throw new UncheckedIOException("nwar_politics.dat ilegível; restaure um backup do mundo", e);
        }
        return s;
    }
}
