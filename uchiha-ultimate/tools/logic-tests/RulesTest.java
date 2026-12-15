import com.uchihaultimate.core.*;
import com.uchihaultimate.eyes.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

/** Testes da logica PURA de olhos (sem Minecraft: usa stubs de NBT). Rodar com tools/logic-tests/run.sh. */
public class RulesTest {
    static int passed, failed;

    static void check(boolean cond, String name) {
        if (cond) passed++;
        else { failed++; System.out.println("FALHOU: " + name); }
    }

    static Eye mk(String owner) { return new Eye(EyeType.MANGEKYO, owner); }
    static Eye et(String owner) { return new Eye(EyeType.ETERNAL, owner); }

    public static void main(String[] a) {
        // ---------- Eye / origem
        Eye e = new Eye(EyeType.MANGEKYO, "itachi", EyeOrigin.ofEntity("narutoto:itachi_npc"));
        Eye back = Eye.fromTag(e.toTag());
        check(back.sameEye(e), "Eye round-trip NBT com origem");
        check(e.equals(mk("itachi")) && !e.sameEye(mk("itachi")), "equals ignora origem; sameEye considera");
        check(Eye.fromTag(new CompoundTag()).equals(Eye.NORMAL), "NBT vazia = olho comum");
        UUID id = UUID.randomUUID();
        String po = EyeOrigin.ofPlayer(id, "Naruto:X");
        check(EyeOrigin.isPlayer(po) && id.equals(EyeOrigin.playerId(po)) && EyeOrigin.displayName(po).equals("Naruto_X"), "origem de jogador");
        check(EyeOrigin.isFrom(po, id) && !EyeOrigin.isFrom(po, UUID.randomUUID()), "origem isFrom");
        check(EyeOrigin.isNpc("npc:narutoto:pain_npc") && EyeOrigin.displayName("npc:narutoto:pain_npc").equals("narutoto:pain_npc"), "origem de npc");
        check(EyeOrigin.clean("lixo").isEmpty() && EyeOrigin.clean("player:naouuid:x").isEmpty() && EyeOrigin.clean(po).equals(po), "origem adulterada e descartada");

        // ---------- check()
        EyeData d = new EyeData();
        check(EyeTransplants.check(d, EyeSide.LEFT, null) == EyeTransplants.Verdict.NOT_AN_EYE, "null nao e olho");
        check(EyeTransplants.check(d, EyeSide.LEFT, Eye.REMOVED) == EyeTransplants.Verdict.NOT_AN_EYE, "orbita nao e olho");
        check(EyeTransplants.check(d, EyeSide.LEFT, new Eye(EyeType.SHARINGAN, "itachi")) == EyeTransplants.Verdict.INVALID_OWNER, "Sharingan com dono = invalido");
        check(EyeTransplants.check(d, EyeSide.LEFT, mk("zzz")) == EyeTransplants.Verdict.INVALID_OWNER, "Mangekyou dono desconhecido = invalido");
        check(EyeTransplants.check(d, EyeSide.LEFT, new Eye(EyeType.RINNEGAN, "pain")).ok(), "Rinnegan do Pain ok");
        check(EyeTransplants.check(d, EyeSide.LEFT, Eye.of(EyeType.BYAKUGAN)).ok(), "Byakugan ok");
        EyeTransplants.apply(d, EyeSide.LEFT, mk("obito"));
        check(EyeTransplants.check(d, EyeSide.LEFT, mk("obito")) == EyeTransplants.Verdict.SAME_EYE, "mesmo olho = SAME_EYE");
        check(EyeTransplants.check(d, EyeSide.LEFT, mk("obito").withOrigin(po)).ok(), "mesmo olho com outra origem pode entrar");
        check(EyeTransplants.check(d, EyeSide.RIGHT, mk("obito")).ok(), "mesmo olho no outro lado ok");

        // ---------- apply: historico
        check(d.hasHistory("mangekyou:obito") && d.hasHistory(Owners.H_SHARINGAN), "apply registra historico");

        // ---------- Eterno (requisito padrao: dois olhos do Itachi)
        EyeData x = new EyeData();
        x.awakened = true; x.awakenedOwner = "sasuke";
        EyeTransplants.apply(x, EyeSide.LEFT, mk("itachi"));
        check(!EyeRules.applyEternal(x) && !x.eternalUnlocked, "um olho do Itachi nao desbloqueia o Eterno");
        EyeTransplants.apply(x, EyeSide.RIGHT, mk("madara"));
        check(!EyeRules.applyEternal(x), "Itachi + Madara nao desbloqueia (sorteio nao foi Itachi)");
        EyeTransplants.apply(x, EyeSide.RIGHT, mk("itachi").withOrigin("npc:narutoto:itachi_npc"));
        check(EyeRules.eternalProgress(x) == 2 && EyeRules.applyEternal(x) && x.eternalUnlocked, "dois olhos do Itachi desbloqueiam");
        check(x.left.type == EyeType.ETERNAL && x.right.type == EyeType.ETERNAL && x.right.origin.equals("npc:narutoto:itachi_npc"), "Mangekyous viram Eterno preservando dono e origem");
        Eye adapted = EyeRules.adapt(x, mk("shisui"));
        check(adapted.type == EyeType.ETERNAL && adapted.owner.equals("shisui"), "futuro Mangekyou entra Eterno");
        check(EyeRules.adapt(x, Eye.of(EyeType.SHARINGAN)).type == EyeType.SHARINGAN, "Sharingan comum nao vira Eterno");

        // Itachi sorteado -> exige Madara
        EyeData y = new EyeData();
        y.awakened = true; y.awakenedOwner = "itachi";
        check(EyeRules.eternalOwner(y).equals("madara"), "sorteio Itachi exige Madara");
        EyeTransplants.apply(y, EyeSide.LEFT, mk("itachi")); EyeTransplants.apply(y, EyeSide.RIGHT, mk("itachi"));
        check(!EyeRules.applyEternal(y), "sorteio Itachi: olhos do Itachi NAO bastam");
        EyeTransplants.apply(y, EyeSide.LEFT, mk("madara")); EyeTransplants.apply(y, EyeSide.RIGHT, mk("madara"));
        check(EyeRules.applyEternal(y) && y.eternalUnlocked, "sorteio Itachi: dois Madara desbloqueiam");
        EyeData n = new EyeData();
        check(EyeRules.eternalOwner(n).equals("itachi"), "sem sorteio exige Itachi");

        // Eterno nunca desbloqueia sozinho com Sharingan comum / Byakugan / Rinnegan
        EyeData z = new EyeData();
        EyeTransplants.apply(z, EyeSide.LEFT, Eye.of(EyeType.SHARINGAN)); EyeTransplants.apply(z, EyeSide.RIGHT, Eye.of(EyeType.RINNEGAN));
        check(!EyeRules.applyEternal(z) && !z.eternalUnlocked && !EyeRules.applyRinne(z), "sem requisito nada evolui sozinho");

        // ---------- Rinne Sharingan
        EyeData r = new EyeData();
        for (String o : Owners.LOTTERY) r.record(Owners.historyMangekyou(o));
        check(!EyeRules.applyRinne(r), "5 Mangekyous sem Rinnegan nao liberam");
        r.record(Owners.H_RINNEGAN);
        check(EyeRules.applyRinne(r) && r.rinneUnlocked && r.activeEye.equals("rinne"), "5 Mangekyous + Rinnegan liberam (sem Byakugan)");
        EyeData r2 = new EyeData();
        for (String o : List.of("madara", "itachi", "shisui", "sasuke")) r2.record(Owners.historyMangekyou(o));
        r2.record(Owners.H_RINNEGAN); r2.record(Owners.H_BYAKUGAN);
        check(!EyeRules.applyRinne(r2), "faltando um Mangekyou nao libera, mesmo com Byakugan");

        // ---------- cegueira por lado
        EyeData b = new EyeData();
        EyeTransplants.apply(b, EyeSide.LEFT, mk("itachi")); EyeTransplants.apply(b, EyeSide.RIGHT, mk("itachi"));
        b.blindMask = 3;
        EyeTransplants.Outcome o1 = EyeTransplants.apply(b, EyeSide.LEFT, Eye.of(EyeType.BYAKUGAN));
        check(!o1.curedBlindness() && o1.clearedSideBlindness() && b.blindMask == 2, "Byakugan no lado cego limpa so aquele lado");
        EyeTransplants.Outcome o2 = EyeTransplants.apply(b, EyeSide.LEFT, Eye.of(EyeType.SHARINGAN));
        check(o2.curedBlindness() && b.blindMask == 0, "qualquer Sharingan cura toda a cegueira");
        b.blindMask = 3;
        EyeTransplants.Outcome o3 = EyeTransplants.apply(b, EyeSide.RIGHT, Eye.of(EyeType.SHARINGAN));
        check(b.blindMask == 0 && o3.curedBlindness(), "Sharingan no lado cego cura (ordem cura->lado)");

        // ---------- remover
        EyeData rm = new EyeData();
        EyeTransplants.apply(rm, EyeSide.LEFT, mk("shisui"));
        rm.blindMask = 1;
        Eye gone = EyeTransplants.remove(rm, EyeSide.LEFT);
        check(gone.owner.equals("shisui") && rm.left.type == EyeType.REMOVED && rm.blindMask == 0 && rm.hasHistory("mangekyou:shisui"), "remover: orbita vazia, cegueira do lado limpa, historico mantido");

        // ---------- sanitize
        EyeData s = new EyeData();
        s.left = new Eye(EyeType.BYAKUGAN, "itachi"); s.right = new Eye(EyeType.MANGEKYO, "xxx");
        s.blindMask = 3; s.activeEye = "madara"; s.awakened = true; s.awakenedOwner = "xxx";
        check(EyeRules.sanitize(s), "sanitize repara");
        check(s.left.owner.isEmpty() && s.right.owner.isEmpty() && s.blindMask == 2 && s.activeEye.isEmpty() && !s.awakened, "sanitize: dono, cegueira, ativo e sorteio");
        check(!EyeRules.sanitize(s), "sanitize e idempotente");
        EyeData sb = new EyeData(); sb.left = Eye.of(EyeType.SHARINGAN); sb.blindMask = 1;
        EyeRules.sanitize(sb);
        check(sb.blindMask == 1, "cegueira num Sharingan comum NAO e apagada");
        EyeData so = new EyeData(); so.left = new Eye(EyeType.SHARINGAN, "madara");
        EyeRules.sanitize(so);
        check(so.left.owner.isEmpty() && so.left.type == EyeType.SHARINGAN, "Sharingan nao carrega dono de Mangekyou");
        EyeData s2 = new EyeData(); s2.left = new Eye(EyeType.REMOVED, "itachi", "npc:x"); s2.blindMask = 1;
        EyeRules.sanitize(s2);
        check(s2.left == Eye.REMOVED && s2.blindMask == 0, "orbita vazia sem dono/origem/cegueira");
        EyeData s3 = new EyeData(); s3.eternalUnlocked = true; s3.left = mk("shisui");
        EyeRules.sanitize(s3);
        check(s3.left.type == EyeType.ETERNAL, "Mangekyou comum com Eterno desbloqueado vira Eterno");

        // ---------- persistencia
        EyeData p = new EyeData();
        p.awakened = true; p.awakenedOwner = "shisui"; p.eternalUnlocked = true; p.rinneUnlocked = true; p.blindMask = 1; p.activeEye = "rinne";
        p.left = new Eye(EyeType.ETERNAL, "itachi", "npc:narutoto:itachi_npc"); p.right = Eye.of(EyeType.BYAKUGAN).withOrigin(po);
        p.record("mangekyou:madara"); p.record("rinnegan");
        EyeData q = EyeData.fromTag(p.toTag());
        check(q.left.sameEye(p.left) && q.right.sameEye(p.right) && q.awakenedOwner.equals("shisui") && q.eternalUnlocked && q.rinneUnlocked
                && q.blindMask == 1 && q.activeEye.equals("rinne") && q.hasHistory("mangekyou:madara") && q.hasHistory("rinnegan"), "EyeData round-trip completo");
        CompoundTag old = new CompoundTag(); // save versao 2 (sem origem)
        CompoundTag l = new CompoundTag(); l.putString("Type", "sharingan"); old.put("Left", l); old.putInt("Version", 2);
        EyeData od = EyeData.fromTag(old);
        check(od.left.type == EyeType.SHARINGAN && od.left.origin.isEmpty() && od.right.type == EyeType.NORMAL, "save v2 carrega");
        check(EyeData.fromTag(null).left.type == EyeType.NORMAL, "tag nula = jogador novo");

        // ---------- preview
        EyeData pv = new EyeData(); pv.awakened = true; pv.awakenedOwner = "obito";
        EyeTransplants.apply(pv, EyeSide.LEFT, mk("itachi"));
        String before = pv.toTag().toString() + pv.left + pv.right + pv.eternalUnlocked;
        EyeTransplants.Preview pr = EyeTransplants.preview(pv, EyeSide.RIGHT, mk("itachi"));
        check(pr.verdict().ok() && pr.unlocksEternal() && pr.result().type == EyeType.ETERNAL && pr.levelAfter() == 3 && pr.levelBefore() == 2, "preview: desbloqueia Eterno");
        check(!pv.eternalUnlocked && pv.right.type == EyeType.NORMAL, "preview nao altera o original");
        EyeTransplants.Preview pr2 = EyeTransplants.preview(pv, EyeSide.RIGHT, mk("obito").withOrigin(po));
        check(!pr2.unlocksEternal() && !pr2.unlocksRinne(), "preview: nada desbloqueia");
        check(EyeTransplants.preview(pv, EyeSide.LEFT, mk("itachi")).verdict() == EyeTransplants.Verdict.SAME_EYE, "preview repete SAME_EYE");

        // ---------- progresso
        EyeData pg = new EyeData();
        List<EyeProgress.Step> st = EyeProgress.steps(pg);
        check(st.size() == 4 && !st.get(0).done() && st.get(1).need() == 2 && st.get(1).arg().equals("itachi") && st.get(3).need() == 6, "progresso inicial");
        EyeTransplants.apply(pg, EyeSide.LEFT, mk("itachi"));
        st = EyeProgress.steps(pg);
        check(st.get(0).done() && st.get(1).have() == 1 && st.get(3).have() == 1, "progresso apos 1 Mangekyou do Itachi");

        // ---------- sorteio uniforme
        int[] c = new int[5];
        RandomSource rs = RandomSource.create(42);
        int N = 100000;
        for (int i = 0; i < N; i++) c[Owners.LOTTERY.indexOf(EyeRules.draw(rs))]++;
        boolean uniform = true;
        for (int v : c) if (Math.abs(v - N / 5) > N * 0.01) uniform = false;
        check(uniform, "sorteio ~20% cada " + Arrays.toString(c));
        EyeData aw = new EyeData();
        String first = EyeRules.ensureAwakened(aw, RandomSource.create(1));
        check(EyeRules.ensureAwakened(aw, RandomSource.create(999)).equals(first), "sorteio nunca e sobrescrito");

        // ---------- REVISAO: dados LEGITIMOS nunca sao apagados pelo sanitize
        EyeData lg = new EyeData();
        lg.awakened = true; lg.awakenedOwner = "obito"; lg.eternalUnlocked = true; lg.rinneUnlocked = true; lg.activeEye = "rinne";
        lg.left = new Eye(EyeType.ETERNAL, "itachi", "npc:narutoto:itachi_npc");
        lg.right = new Eye(EyeType.RINNEGAN, "pain", po);
        lg.blindMask = 0;
        for (String o : Owners.LOTTERY) lg.record(Owners.historyMangekyou(o));
        lg.record(Owners.H_RINNEGAN); lg.record(Owners.H_BYAKUGAN);
        String legitBefore = lg.toTag().toString();
        check(!EyeRules.sanitize(lg), "estado legitimo completo: sanitize nao muda nada");
        check(lg.toTag().toString().equals(legitBefore), "estado legitimo completo: NBT identica");
        EyeData lb = new EyeData(); lb.left = mk("itachi"); lb.right = Eye.of(EyeType.BYAKUGAN).withOrigin(po); lb.blindMask = 1; lb.activeEye = "itachi";
        check(!EyeRules.sanitize(lb) && lb.blindMask == 1 && lb.activeEye.equals("itachi") && lb.right.origin.equals(po), "cegueira real, olho ativo valido e origem sao mantidos");
        EyeData lo = new EyeData(); lo.left = new Eye(EyeType.NORMAL, "", po);
        check(!EyeRules.sanitize(lo) && lo.left.origin.equals(po), "olho comum doado mantem a origem");
        EyeData lo2 = new EyeData(); lo2.left = new Eye(EyeType.NORMAL, "itachi", po);
        EyeRules.sanitize(lo2);
        check(lo2.left.owner.isEmpty() && lo2.left.origin.equals(po), "olho comum perde so o dono invalido, nao a origem");
        EyeData lo3 = new EyeData(); lo3.left = new Eye(EyeType.RINNEGAN, "itachi", po);
        EyeRules.sanitize(lo3);
        check(lo3.left.owner.isEmpty() && lo3.left.origin.equals(po), "Rinnegan com dono de Mangekyou: so o dono e limpo");

        // ---------- REVISAO: evolucao preserva dono e origem (o MESMO olho evolui)
        Eye evo = new Eye(EyeType.MANGEKYO, "madara", "npc:narutoto:madara_npc").withType(EyeType.ETERNAL);
        check(evo.owner.equals("madara") && evo.origin.equals("npc:narutoto:madara_npc") && evo.type == EyeType.ETERNAL, "withType preserva dono e origem");

        // ---------- REVISAO: colecao permanente sobrevive a retirada, troca e ao sanitize
        EyeData col = new EyeData();
        for (String o : List.of("madara", "itachi", "shisui", "sasuke")) { EyeTransplants.apply(col, EyeSide.LEFT, mk(o)); }
        EyeTransplants.apply(col, EyeSide.RIGHT, mk("obito"));
        EyeTransplants.remove(col, EyeSide.LEFT); EyeTransplants.remove(col, EyeSide.RIGHT);
        EyeTransplants.apply(col, EyeSide.LEFT, Eye.of(EyeType.BYAKUGAN));
        check(col.hasHistory("mangekyou:madara") && col.hasHistory("mangekyou:itachi") && col.hasHistory("mangekyou:shisui")
                && col.hasHistory("mangekyou:sasuke") && col.hasHistory("mangekyou:obito"), "colecao: os 5 Mangekyous continuam no historico sem nenhum olho instalado");
        check(!EyeRules.applyRinne(col), "colecao completa mas sem Rinnegan: Rinne nao libera");
        EyeTransplants.apply(col, EyeSide.RIGHT, Eye.of(EyeType.RINNEGAN));
        check(EyeRules.applyRinne(col) && col.rinneUnlocked, "colecao + Rinnegan libera o Rinne Sharingan com olhos que nao sao Mangekyou");
        EyeData col2 = EyeData.fromTag(col.toTag());
        check(col2.rinneUnlocked && col2.hasHistory("mangekyou:obito"), "colecao e Rinne persistem (round-trip)");
        EyeTransplants.remove(col2, EyeSide.RIGHT);
        check(col2.rinneUnlocked && col2.hasHistory("rinnegan"), "retirar o Rinnegan nao desfaz o Rinne Sharingan nem o historico");

        // ---------- REVISAO: sorteio sobrevive a troca de olhos e nao e refeito
        EyeData sw = new EyeData(); String drawn = EyeRules.ensureAwakened(sw, RandomSource.create(7));
        EyeTransplants.apply(sw, EyeSide.LEFT, Eye.of(EyeType.SHARINGAN)); EyeTransplants.remove(sw, EyeSide.LEFT);
        check(EyeRules.ensureAwakened(sw, RandomSource.create(8)).equals(drawn) && sw.hasHistory(Owners.historyMangekyou(drawn)), "sorteio e historico do sorteio sobrevivem a trocas");

        // ---------- REVISAO: Eterno com pares mistos / olho removido
        EyeData mx = new EyeData();
        EyeTransplants.apply(mx, EyeSide.LEFT, mk("itachi")); EyeTransplants.apply(mx, EyeSide.RIGHT, mk("itachi"));
        EyeTransplants.remove(mx, EyeSide.RIGHT);
        check(!EyeRules.applyEternal(mx), "Eterno nao desbloqueia com um olho retirado");
        EyeTransplants.apply(mx, EyeSide.RIGHT, new Eye(EyeType.ETERNAL, "itachi"));
        check(EyeRules.applyEternal(mx), "Eterno ja instalado conta como Mangekyou do dono");
        check(!EyeTransplants.preview(mx, EyeSide.LEFT, Eye.of(EyeType.SHARINGAN)).unlocksEternal(), "preview: Sharingan nao desbloqueia nada");
        check(EyeTransplants.preview(mx, EyeSide.LEFT, Eye.of(EyeType.BYAKUGAN)).levelAfter() >= 0, "preview Byakugan ok");

        System.out.println("Testes: " + passed + " ok, " + failed + " falharam");
        System.exit(failed == 0 ? 0 : 1);
    }
}
