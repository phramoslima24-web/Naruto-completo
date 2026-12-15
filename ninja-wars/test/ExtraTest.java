import br.nwar.core.*;
import java.io.IOException;
import java.util.UUID;

/** Testes adicionais da Parte 8 (regras, anti-abuso, persistência). Não dependem do Minecraft. */
public class ExtraTest {
    static int checks;
    static void ok(boolean c, String m) { checks++; if (!c) throw new AssertionError(m); }
    static void err(Msg m, String key, String what) {
        checks++;
        if (m == null || !m.key().equals("nwar.error." + key))
            throw new AssertionError(what + " (esperado erro " + key + ", veio " + (m == null ? "sucesso" : m.key()) + ")");
    }

    static Settings cfg() { Settings c = new Settings(); c.goal = 50; return c; }
    static UUID id() { return UUID.randomUUID(); }

    static void kages() {
        Politics p = new Politics(cfg());
        UUID a = id(), b = id();
        ok(p.appoint("konoha", "konoha", a, "A", 0) == null, "nomear A");
        ok(p.appoint("konoha", "konoha", b, "B", 1) == null && p.isKage(b, "konoha") && !p.isKage(a, "konoha"), "transferência");
        ok(p.log.stream().anyMatch(l -> l[1].equals("kage_removed") && l[3].equals("A")), "remoção do anterior registrada");
        err(p.appoint("konoha", "konoha", b, "B", 2), "already_kage", "mesmo kage");
        // A virou Kage de Suna depois de trocar de vila: só um cargo por jogador
        ok(p.appoint("suna", "suna", b, "B", 3) == null && !p.isKage(b, "konoha") && p.isKage(b, "suna"), "um cargo por jogador");
        ok(p.kages.size() == 1, "sem Kage duplicado");
        err(p.removeKage("konoha", 4), "no_kage", "remover sem kage");
        ok(p.removeKage("suna", 4) == null && p.kages.isEmpty(), "renúncia/remoção");
        err(p.appoint("xyz", "xyz", a, "A", 5), "unknown_village", "vila inexistente");
    }

    static void participation() {
        Politics p = new Politics(cfg());
        UUID a = id(), b = id(), c = id();
        err(p.join(a, "A", "konoha", false), "no_war", "sem guerra");
        ok(p.declareWar("konoha", "iwa", 0) == null, "guerra");
        ok(p.join(a, "A", "konoha", false) == null, "entrar");
        err(p.join(a, "A", "konoha", false), "already_joined", "entrar duas vezes");
        ok(p.leave(a, "konoha", false) == null, "sair");
        err(p.leave(a, "konoha", false), "not_participant", "sair duas vezes");
        ok(p.join(a, "A", "konoha", false) == null, "voltar");
        ok(p.leave(a, "konoha", true) == null, "dispensar");
        err(p.join(a, "A", "konoha", false), "banned", "dispensado não volta sozinho");
        ok(p.join(a, "A", "konoha", true) == null, "Kage reconvoca");
        // jogador inscrito por um apoiador que depois passa à vila líder: precisa de nova guerra
        p.proposeAlliance("konoha", "suna", 0); p.answer(Politics.ALLIANCE, "konoha", "suna", true, 0);
        p.support("suna", "konoha", 0);
        UUID m = id();
        ok(p.join(m, "M", "suna", false) == null, "entra pelo apoiador");
        err(p.join(m, "M", "konoha", false), "changed_village", "mudou de vila");
        err(p.leave(c, "konoha", false), "not_participant", "nunca entrou");
        ok(p.join(b, "B", "iwa", false) == null, "defensor entra");
        // saiu da guerra: não pontua
        p.leave(a, "konoha", false);
        long t = cfg().preparationMs + 1;
        ok(p.playerKill(a, "konoha", b, "iwa", t) == 0, "quem saiu não pontua");
        p.join(a, "A", "konoha", false);
        ok(p.playerKill(b, "iwa", a, "konoha", t) == 10, "defensor pontua");
        ok(p.war(1).scoreB == 10 && p.war(1).scoreA == 0, "placar por lado");
        ok(p.playerKill(a, "konoha", a, "konoha", t + 1) == 0, "suicídio não conta");
        ok(p.playerKill(a, "konoha", id(), null, t + 1) == 0, "vítima sem vila");
    }

    static void scoringAndRewards() {
        Settings c = cfg();
        Politics p = new Politics(c);
        UUID a = id(), b = id(), small = id();
        p.appoint("iwa", "iwa", b, "B", 0);
        p.declareWar("konoha", "iwa", 0);
        p.join(a, "A", "konoha", false); p.join(b, "B", "iwa", false); p.join(small, "S", "konoha", false);
        long t = c.preparationMs + 1;
        ok(p.playerKill(a, "konoha", b, "iwa", t) == c.pointsKage, "Kage vale 30");
        ok(p.npcKill(small, "konoha", "iwa", "narutoto:iwa_genin", t) == 2, "genin");
        ok(p.npcKill(small, "konoha", "iwa", "narutoto:iwa_chunin", t) == 4, "chunin");
        ok(p.npcKill(small, "konoha", "konoha", "narutoto:konoha_jonin", t) == 0, "NPC da própria vila");
        for (int i = 0; i < 20; i++) p.npcKill(a, "konoha", "iwa", "narutoto:iwa_jonin", t); // teto 100
        ok(p.war(1).participants.get(a).npcPoints <= c.npcPointCap, "teto de NPC");
        War w = p.war(1);
        ok(w.status == War.Status.ENDED && w.result == War.Result.VICTORY_A, "meta atingida");
        Politics.Reward ra = p.pending.get(a);
        ok(ra != null && ra.xp == w.participants.get(a).points * 2 + 100, "bônus de vencedor");
        ok(!p.pending.containsKey(small), "abaixo do mínimo não recebe");
        ok(!p.pending.containsKey(b), "perdedor sem pontos não recebe");
        ok(p.truceLeft("iwa", t) > p.truceLeft("konoha", t), "derrotado tem trégua dobrada");
        int xp = ra.xp;
        // eventos depois do fim não pontuam nem pagam de novo
        ok(p.playerKill(a, "konoha", b, "iwa", t + 10 * 60_000L) == 0, "guerra encerrada");
        ok(p.npcKill(a, "konoha", "iwa", "narutoto:iwa_jonin", t + 10 * 60_000L) == 0, "npc após o fim");
        err(p.surrender("iwa", t), "no_war", "render após o fim");
        err(p.cancel(1, t), "no_war", "cancelar após o fim");
        p.tick(t + c.maxWarMs * 2);
        ok(p.pending.get(a).xp == xp && w.result == War.Result.VICTORY_A, "recompensa única");
        ok(p.rivals("konoha", "iwa"), "rivalidade automática");
        // pagamento zera o pendente
        p.pending.remove(a);
        ok(p.pending.isEmpty(), "pagamento remove pendência");
    }

    static void surrenderCancelDraw() {
        Settings c = cfg();
        Politics p = new Politics(c);
        p.declareWar("konoha", "suna", 0);
        err(p.surrender("kiri", 1), "no_war", "vila de fora");
        ok(p.surrender("konoha", 1) == null && p.war(1).result == War.Result.VICTORY_B, "atacante se rende");
        ok(p.log.stream().anyMatch(l -> l[1].equals("war_surrender")), "rendição registrada");
        ok(p.drain().stream().anyMatch(m -> m.key().equals("nwar.news.war_surrender")), "rendição anunciada");
        long t = 10;
        ok(p.declareWar("konoha", "kiri", t) != null, "atacante em trégua (dobrada)");
        ok(p.declareWar("kiri", "konoha", t) == null, "o derrotado ainda pode ser alvo");
        ok(p.cancel(2, t) == null && p.war(2).result == War.Result.CANCELLED, "OP cancela");
        ok(p.declareWar("konoha", "kiri", t) != null && p.pending.isEmpty(), "cancelada: sem recompensa");
        // empate por tempo
        Politics q = new Politics(c);
        UUID a = id(), b = id();
        q.declareWar("konoha", "suna", 0);
        q.join(a, "A", "konoha", false); q.join(b, "B", "suna", false);
        long start = c.preparationMs;
        q.playerKill(a, "konoha", b, "suna", start + 1);
        q.playerKill(b, "suna", a, "konoha", start + 2);
        q.tick(start + c.maxWarMs - 1);
        ok(q.war(1).status == War.Status.ACTIVE, "ainda em andamento");
        q.tick(start + c.maxWarMs);
        ok(q.war(1).result == War.Result.DRAW, "empate");
        ok(q.pending.get(a).xp == 10 && q.pending.get(b).xp == 10, "empate paga pontos sem bônus");
        // vitória por pontos no tempo
        Politics r = new Politics(c);
        r.declareWar("konoha", "suna", 0);
        r.join(a, "A", "konoha", false);
        r.npcKill(a, "konoha", "suna", "narutoto:suna_jonin", start + 1);
        r.tick(start + c.maxWarMs);
        ok(r.war(1).result == War.Result.VICTORY_A, "mais pontos vence no tempo");
    }

    static void diplomacy() {
        Settings c = cfg();
        Politics p = new Politics(c);
        err(p.proposeAlliance("konoha", "konoha", 0), "same_village", "mesma vila");
        err(p.proposeAlliance("konoha", "xx", 0), "unknown_village", "vila inexistente");
        ok(p.proposeAlliance("konoha", "suna", 0) == null, "propor");
        err(p.proposeAlliance("konoha", "suna", 1), "already_proposed", "duplicada");
        err(p.proposeAlliance("suna", "konoha", 1), "already_proposed", "proposta inversa");
        err(p.answer(Politics.ALLIANCE, "iwa", "suna", true, 1), "no_proposal", "sem proposta");
        ok(p.answer(Politics.ALLIANCE, "konoha", "suna", false, 2) == null && !p.allied("konoha", "suna"), "recusar");
        ok(p.proposeAlliance("konoha", "suna", 3) == null, "propor de novo");
        err(p.answer(Politics.ALLIANCE, "konoha", "suna", true, 3 + c.proposalMs + 1), "no_proposal", "proposta expirada");
        ok(p.proposeAlliance("konoha", "suna", 4 + c.proposalMs) == null, "propor após expirar");
        ok(p.answer(Politics.ALLIANCE, "konoha", "suna", true, 5 + c.proposalMs) == null && p.allied("suna", "konoha"), "aceitar");
        ok(p.alliesOf("konoha").contains("suna") && p.alliesOf("iwa").isEmpty(), "alliesOf");
        err(p.proposeAlliance("konoha", "suna", 6 + c.proposalMs), "already_allied", "já aliadas");
        err(p.declareRivalry("konoha", "suna", 7), "allied", "rivalidade entre aliados");
        ok(p.declareRivalry("konoha", "iwa", 7) == null && p.rivalsOf("konoha").contains("iwa"), "rivalidade");
        err(p.declareRivalry("iwa", "konoha", 8), "already_rivals", "rivalidade repetida");
        ok(p.endRivalry("iwa", "konoha", 8) == null, "fim da rivalidade");
        err(p.endRivalry("iwa", "konoha", 8), "not_rivals", "fim repetido");
        err(p.endAlliance("konoha", "kiri", 9), "not_allied", "encerrar inexistente");
        // alianças com apoio militar
        long t = 100;
        ok(p.declareWar("iwa", "kiri", t) == null, "guerra");
        err(p.support("suna", "konoha", t), "not_leaders", "konoha não está em guerra");
        err(p.support("kumo", "iwa", t), "not_allied", "apoio sem aliança");
        p.proposeAlliance("konoha", "iwa", t); p.answer(Politics.ALLIANCE, "konoha", "iwa", true, t);
        ok(p.support("konoha", "iwa", t) == null && p.war(1).sideA.contains("konoha"), "apoio ao atacante");
        err(p.support("konoha", "iwa", t), "busy", "apoio duplicado");
        err(p.proposeAlliance("kiri", "konoha", t), "at_war", "aliança com inimigo da guerra");
        err(p.declareWar("konoha", "kumo", t), "busy", "apoiador ocupado");
        // jogador do apoiador pontua pelo lado certo
        UUID k = id(), v = id();
        p.join(k, "K", "konoha", false); p.join(v, "V", "kiri", false);
        long act = t + c.preparationMs + 1;
        ok(p.playerKill(k, "konoha", v, "kiri", act) == 10 && p.war(1).scoreA == 10, "apoiador soma ao lado A");
        ok(p.endAlliance("konoha", "iwa", act) == null && !p.war(1).involves("konoha"), "fim da aliança remove apoio");
        ok(!p.war(1).participants.get(k).enrolled, "apoiador desinscrito");
        ok(p.playerKill(k, "konoha", v, "kiri", act + 1) == 0, "ex-apoiador não pontua");
        ok(p.war(1).scoreA == 10, "pontos já feitos permanecem");
        // paz
        ok(p.proposePeace("iwa", "kiri", act) == null, "propor paz");
        err(p.proposePeace("kiri", "iwa", act), "already_proposed", "paz inversa");
        err(p.proposePeace("iwa", "kumo", act), "not_leaders", "paz com quem não luta");
        ok(p.answer(Politics.PEACE, "iwa", "kiri", false, act) == null && p.war(1).status == War.Status.ACTIVE, "recusar paz");
        p.proposePeace("kiri", "iwa", act);
        ok(p.answer(Politics.PEACE, "kiri", "iwa", true, act) == null && p.war(1).result == War.Result.PEACE, "aceitar paz");
        ok(p.proposals.isEmpty(), "propostas limpas");
        err(p.declareWar("konoha", "iwa", act + 2), "cooldown", "intervalo após romper aliança");
        // proposta de paz pendente some quando a guerra termina por outro caminho
        Politics q = new Politics(c);
        q.declareWar("konoha", "suna", 0);
        q.proposePeace("konoha", "suna", 1);
        q.surrender("suna", 2);
        ok(q.proposals.isEmpty(), "paz pendente removida no fim");
    }

    static void mobilization() {
        Politics p = new Politics(cfg());
        UUID e1 = id(), e2 = id();
        ok(p.mobilizedCount("konoha") == 0, "vazio");
        p.declareWar("konoha", "suna", 0);
        p.trackMobilized(e1, 1, "konoha"); p.trackMobilized(e2, 1, "konoha");
        ok(p.mobilizedCount("konoha") == 2 && p.mobilizedCount("suna") == 0, "contagem");
        p.untrackMobilized(e1); p.untrackMobilized(e1);
        ok(p.mobilizedCount("konoha") == 1, "morte descontada uma única vez");
        Politics q = Politics.load(p.save(), cfg());
        ok(q.mobilizedCount("konoha") == 1, "persistência dos mobilizados");
        q.cancel(1, 5);
        ok(q.mobilized.isEmpty() && q.mobilizedCount("konoha") == 0, "fim da guerra limpa mobilizados");
    }

    static void persistence() {
        Settings c = cfg();
        Politics p = new Politics(c);
        UUID a = id(), b = id(), k = id();
        p.appoint("konoha", "konoha", k, "K", 0);
        p.proposeAlliance("kumo", "kiri", 0);
        p.declareWar("konoha", "iwa", 0);
        p.join(a, "A", "konoha", false); p.join(b, "B", "iwa", false);
        long t = c.preparationMs + 1;
        p.playerKill(a, "konoha", b, "iwa", t);
        p.trackMobilized(id(), 1, "iwa");
        Politics q = Politics.load(p.save(), c);
        ok(q.kages.get("konoha").name.equals("K") && q.isKage(k, "konoha"), "kage");
        ok(q.proposals.size() == 1, "proposta");
        ok(q.war(1).scoreA == 10 && q.war(1).participants.get(b).deaths == 1, "guerra e participantes");
        ok(q.playerKill(a, "konoha", b, "iwa", t + 1) == 0, "anti-farm sobrevive ao reinício");
        ok(q.playerKill(a, "konoha", b, "iwa", t + c.repeatKillMs + 2) == 10, "anti-farm expira");
        ok(java.util.Arrays.equals(q.save(), Politics.load(q.save(), c).save()), "save/load idempotente");
        ok(Politics.load(new byte[0], c).wars.isEmpty(), "dados vazios");
        // compatibilidade com o formato 1 (sem abates recentes e mobilizados)
        Politics clean = new Politics(c);
        clean.appoint("suna", "suna", a, "A", 0);
        clean.declareWar("suna", "kiri", 0);
        byte[] v2 = clean.save();
        byte[] v1 = java.util.Arrays.copyOf(v2, v2.length - 8);
        v1[3] = 1;
        Politics old = Politics.load(v1, c);
        ok(old.isKage(a, "suna") && old.war(1) != null && old.mobilized.isEmpty(), "formato antigo");
        // dados corrompidos não podem virar um estado vazio silenciosamente
        byte[] bad = java.util.Arrays.copyOf(p.save(), 40);
        boolean threw = false;
        try { Politics.load(bad, c); } catch (RuntimeException e) { threw = true; }
        ok(threw, "corrupção gera erro");
        byte[] future = p.save(); future[3] = 99;
        threw = false;
        try { Politics.load(future, c); } catch (RuntimeException e) { threw = true; }
        ok(threw, "versão futura gera erro");
        // reinício no meio da guerra: pontos e recompensas pendentes
        Politics r = Politics.load(p.save(), c);
        for (int i = 0; i < 6; i++) r.npcKill(a, "konoha", "iwa", "narutoto:iwa_jonin", t + 1);
        ok(r.war(1).status == War.Status.ENDED, "fim após reinício");
        Politics r2 = Politics.load(r.save(), c);
        ok(r2.pending.get(a).xp == r.pending.get(a).xp && r2.war(1).result == War.Result.VICTORY_A, "recompensa pendente persiste");
    }

    static void housekeeping() {
        Settings c = cfg();
        c.maxEndedWars = 3;
        Politics p = new Politics(c);
        long t = 0;
        String[] vs = {"konoha", "suna", "kiri", "kumo", "iwa"};
        for (int i = 0; i < 6; i++) {
            ok(p.declareWar(vs[i % 5], vs[(i + 1) % 5], t) == null, "guerra " + i);
            p.cancel(p.wars.get(p.wars.size() - 1).id, t);
        }
        ok(p.wars.size() == 3 && p.wars.get(0).id == 4, "histórico limitado às mais recentes");
        ok(p.declareWar("konoha", "kiri", t) == null && p.wars.get(p.wars.size() - 1).id == 7, "ids não se repetem");
        p.cancel(7, t);
        // trégua expirada é removida
        p.declareWar("iwa", "suna", 0);
        p.surrender("iwa", 0);
        ok(!p.cooldowns.isEmpty(), "trégua registrada");
        p.tick(c.warCooldownMs * 3);
        ok(p.cooldowns.isEmpty(), "trégua expirada limpa");
        // Kage troca de vila
        UUID k = id();
        p.appoint("kumo", "kumo", k, "K", 0);
        p.checkMember(k, "kumo", 1);
        ok(p.isKage(k, "kumo"), "mesma vila mantém cargo");
        p.checkMember(k, null, 2);
        ok(!p.isKage(k, "kumo"), "sem vila perde o cargo");
    }

    public static void main(String[] args) throws IOException {
        kages(); participation(); scoringAndRewards(); surrenderCancelDraw(); diplomacy();
        mobilization(); persistence(); housekeeping();
        System.out.println("EXTRA: " + checks + " verificações OK");
    }
}
