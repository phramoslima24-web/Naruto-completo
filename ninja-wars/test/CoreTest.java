import br.nwar.core.*;
import java.util.UUID;

public class CoreTest {
    static void ok(boolean c, String m) { if (!c) throw new AssertionError(m); }

    public static void main(String[] args) {
        Settings c = new Settings();
        c.goal = 40;
        Politics p = new Politics(c);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), x = UUID.randomUUID();
        ok(p.appoint("konoha", "suna", a, "A", 0) != null, "kage de outra vila");
        ok(p.appoint("konoha", "konoha", a, "A", 0) == null, "nomear");
        ok(p.appoint("konoha", "konoha", x, "X", 0) == null && !p.isKage(a, "konoha"), "um kage só");
        ok(p.proposeAlliance("konoha", "suna", 0) == null, "propor");
        ok(p.answer(Politics.ALLIANCE, "konoha", "suna", true, 1) == null, "aceitar");
        ok(p.declareWar("konoha", "suna", 2) != null, "guerra entre aliados");
        ok(p.declareWar("konoha", "iwa", 2) == null, "declarar");
        ok(p.declareWar("kiri", "iwa", 2) != null, "uma guerra por vila");
        ok(p.support("suna", "konoha", 3) == null, "apoio");
        ok(p.join(a, "A", "konoha", false) == null && p.join(b, "B", "iwa", false) == null, "participar");
        ok(p.join(x, "X", null, false) != null, "sem vila");
        ok(p.playerKill(a, "konoha", b, "iwa", 5) == 0, "preparação");
        long t = c.preparationMs + 10;
        ok(p.playerKill(a, "konoha", b, "iwa", t) == 10, "abate");
        ok(p.playerKill(a, "konoha", b, "iwa", t + 1) == 0, "anti-farm");
        ok(p.playerKill(x, "konoha", b, "iwa", t) == 0, "não inscrito");
        ok(p.npcKill(a, "konoha", "suna", "narutoto:suna_jonin", t) == 0, "aliado não conta");
        ok(p.npcKill(a, "konoha", "iwa", "narutoto:iwa_jonin", t) == 7, "npc");
        p.dirty = false;
        Politics q = Politics.load(p.save(), c);
        ok(q.war(1).scoreA == 17 && q.allied("suna", "konoha") && q.isKage(x, "konoha"), "persistência");
        ok(q.war(1).participants.get(a).points == 17, "participante salvo");
        ok(q.endAlliance("konoha", "suna", t) == null && !q.war(1).involves("suna"), "apoio removido");
        for (int i = 0; i < 4; i++) q.npcKill(a, "konoha", "iwa", "narutoto:iwa_jonin", t);
        ok(q.war(1).status == War.Status.ENDED && q.war(1).result == War.Result.VICTORY_A, "vitória");
        ok(q.pending.get(a).xp > 0 && !q.pending.containsKey(b), "recompensa");
        ok(q.declareWar("iwa", "kiri", t + 1) != null, "trégua");
        ok(q.declareWar("kiri", "kumo", t) == null && q.proposePeace("kumo", "kiri", t) == null, "paz proposta");
        ok(q.answer(Politics.PEACE, "kumo", "kiri", true, t) == null && q.war(2).result == War.Result.PEACE, "paz");
        ok(q.declareWar("suna", "konoha", t) != null, "intervalo após fim de aliança");
        q.checkMember(x, "iwa", t);
        ok(q.kages.isEmpty(), "troca de vila");
        System.out.println("TODOS OS TESTES PASSARAM");
    }
}
