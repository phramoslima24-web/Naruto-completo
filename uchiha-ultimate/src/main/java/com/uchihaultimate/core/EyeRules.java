package com.uchihaultimate.core;

import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeSide;
import com.uchihaultimate.eyes.EyeType;
import net.minecraft.util.RandomSource;

/**
 * Regras PURAS (sem mundo/rede) sobre {@link EyeData}: sorteio, Eterno, Rinne Sharingan, cegueira e consistencia.
 * Separadas da logica de servidor ({@link EyeService}) para ficarem simples de auditar e de testar.
 */
public final class EyeRules {
    private EyeRules() {}

    /** Sorteio do primeiro despertar: exatamente 20% para cada um dos cinco (indice uniforme em 0..4). */
    public static String draw(RandomSource random) {
        return Owners.LOTTERY.get(random.nextInt(Owners.LOTTERY.size()));
    }

    /**
     * Registra o resultado do primeiro despertar. NUNCA sobrescreve um resultado ja registrado.
     * @return o resultado vigente (o novo, se acabou de sortear; o antigo, se ja existia)
     */
    public static String ensureAwakened(EyeData data, RandomSource random) {
        if (data.awakened && Owners.isMangekyouOwner(data.awakenedOwner)) return data.awakenedOwner;
        String result = draw(random);
        data.awakened = true;
        data.awakenedOwner = result;
        data.record(Owners.H_SHARINGAN);
        data.record(Owners.historyMangekyou(result));
        return result;
    }

    // ================================================================== Mangekyou Eterno

    /**
     * Dono dos Mangekyous exigidos nos DOIS olhos para despertar o Eterno: os do Itachi; se o primeiro despertar
     * sorteou o proprio Itachi, os do Madara (progressao acordada do projeto, ver REGRAS_IMPLEMENTADAS.md).
     */
    public static String eternalOwner(EyeData data) {
        return Owners.ITACHI.equals(data.awakenedOwner) ? Owners.MADARA : Owners.ITACHI;
    }

    /** O olho e um Mangekyou (comum ou Eterno) do dono informado? */
    public static boolean isMangekyouOf(Eye eye, String owner) {
        return EyeData.isMangekyouEye(eye) && owner.equals(eye.owner);
    }

    /** Quantos dos dois olhos satisfazem o requisito do Eterno (0..2). */
    public static int eternalProgress(EyeData data) {
        String need = eternalOwner(data);
        int n = 0;
        if (isMangekyouOf(data.left, need)) n++;
        if (isMangekyouOf(data.right, need)) n++;
        return n;
    }

    /** Os dois olhos instalados cumprem o requisito do Eterno? */
    public static boolean bothRequired(EyeData data) {
        return eternalProgress(data) == 2;
    }

    /**
     * Mangekyou Eterno: desbloqueia com os dois olhos exigidos ({@link #eternalOwner}) e evolui TODOS os Mangekyous
     * atuais para Eterno (dono e origem preservados). Depois de desbloqueado, todo Mangekyou futuro tambem e Eterno
     * ({@link #adapt}). Nunca desbloqueia sozinho: sem os dois olhos, nada muda.
     * @return true se ALGO mudou (desbloqueou agora ou converteu algum olho)
     */
    public static boolean applyEternal(EyeData data) {
        boolean changed = false;
        if (!data.eternalUnlocked && bothRequired(data)) {
            data.eternalUnlocked = true;
            changed = true;
        }
        if (data.eternalUnlocked) {
            for (EyeSide side : EyeSide.values()) {
                Eye eye = data.get(side);
                if (eye.type == EyeType.MANGEKYO) {
                    data.set(side, eye.withType(EyeType.ETERNAL));
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** Olho que realmente entra ao instalar: com o Eterno desbloqueado, todo Mangekyou vira Eterno. */
    public static Eye adapt(EyeData data, Eye incoming) {
        if (data.eternalUnlocked && incoming.type == EyeType.MANGEKYO) return incoming.withType(EyeType.ETERNAL);
        return incoming;
    }

    // ================================================================== Rinne Sharingan

    /** Rinne Sharingan: libera quando os cinco Mangekyous e o Rinnegan estao no historico (Byakugan NAO e exigido). */
    public static boolean applyRinne(EyeData data) {
        if (data.rinneUnlocked || !data.rinneRequirementsMet()) return false;
        data.rinneUnlocked = true;
        data.activeEye = "rinne";
        return true;
    }

    // ================================================================== cegueira (Izanagi / Izanami)

    /** Instalar qualquer Sharingan (comum, os cinco Mangekyous ou Eterno) devolve a visao. */
    public static boolean cures(Eye incoming) {
        return EyeData.isSharinganFamily(incoming);
    }

    /** Cura a cegueira. @return true se havia cegueira. */
    public static boolean cureBlindness(EyeData data) {
        if (data.blindMask == 0) return false;
        data.blindMask = 0;
        return true;
    }

    /**
     * Um olho novo (ou a orbita vazia) ocupa o lado: a cegueira daquele lado deixa de existir, porque ela pertencia ao
     * olho que saiu. @return true se havia cegueira naquele lado.
     */
    public static boolean clearBlindSide(EyeData data, EyeSide side) {
        int bit = 1 << side.ordinal();
        if ((data.blindMask & bit) == 0) return false;
        data.blindMask &= ~bit;
        return true;
    }

    // ================================================================== olho ativo

    /**
     * Olho \"ativo\" (define o Susanoo do personagem): o preferido do jogador se ainda for valido, senao o do olho
     * esquerdo, senao o do direito, senao o Rinne Sharingan (se liberado). Vazio = nenhum.
     */
    public static String resolveActive(EyeData data) {
        java.util.List<String> owners = data.installedOwners();
        String want = data.activeEye;
        if (!want.isEmpty()) {
            if ("rinne".equals(want) && data.rinneUnlocked) return "rinne";
            if (owners.contains(want)) return want;
        }
        if (!owners.isEmpty()) return owners.get(0);
        return data.rinneUnlocked ? "rinne" : "";
    }

    // ================================================================== consistencia (estados impossiveis)

    /**
     * Repara estados oculares IMPOSSIVEIS, silenciosamente e de forma idempotente:
     * <ul>
     *   <li>orbita vazia ou olho comum nao carregam dono; Sharingan/Byakugan/Rinnegan nao carregam dono de Mangekyou;</li>
     *   <li>Mangekyou/Eterno com dono desconhecido perde o dono (continua valendo como Mangekyou sem dono);</li>
     *   <li>cegueira (Izanagi/Izanami) so existe em olho da familia Sharingan: o bit de um lado vazio, comum ou
     *       Byakugan e removido;</li>
     *   <li>olho ativo preferido apontando para algo que nao esta mais instalado e volta para automatico;</li>
     *   <li>Mangekyou comum com o Eterno ja desbloqueado vira Eterno;</li>
     *   <li>sorteio gravado com dono invalido e descartado (o proximo despertar sorteia de novo, sem poderes extras).</li>
     * </ul>
     * @return true se algo foi reparado
     */
    public static boolean sanitize(EyeData data) {
        boolean changed = false;
        for (EyeSide side : EyeSide.values()) {
            Eye eye = data.get(side);
            Eye fixed = cleanEye(eye);
            if (fixed != eye) {
                data.set(side, fixed);
                changed = true;
            }
            int bit = 1 << side.ordinal();
            if ((data.blindMask & bit) != 0 && !EyeData.isSharinganFamily(data.get(side))) {
                data.blindMask &= ~bit;
                changed = true;
            }
        }
        if (data.awakened && !Owners.isMangekyouOwner(data.awakenedOwner)) {
            data.awakened = false;
            data.awakenedOwner = "";
            changed = true;
        }
        if (!data.activeEye.isEmpty() && !isValidActive(data, data.activeEye)) {
            data.activeEye = "";
            changed = true;
        }
        if (applyEternalConversionOnly(data)) changed = true;
        return changed;
    }

    private static boolean isValidActive(EyeData data, String id) {
        return ("rinne".equals(id) && data.rinneUnlocked) || data.installedOwners().contains(id);
    }

    private static boolean applyEternalConversionOnly(EyeData data) {
        if (!data.eternalUnlocked) return false;
        boolean changed = false;
        for (EyeSide side : EyeSide.values()) {
            Eye eye = data.get(side);
            if (eye.type == EyeType.MANGEKYO) {
                data.set(side, eye.withType(EyeType.ETERNAL));
                changed = true;
            }
        }
        return changed;
    }

    /** Versao sem estados impossiveis de um olho (retorna a MESMA instancia se ja estava correto). */
    static Eye cleanEye(Eye eye) {
        switch (eye.type) {
            case REMOVED:
                return eye.owner.isEmpty() && eye.origin.isEmpty() ? eye : Eye.REMOVED;
            case NORMAL:
                return eye.owner.isEmpty() ? eye : new Eye(EyeType.NORMAL, "", eye.origin);
            case MANGEKYO:
            case ETERNAL:
                if (eye.owner.isEmpty() || Owners.isMangekyouOwner(eye.owner)) return eye;
                return new Eye(eye.type, "", eye.origin);
            case RINNEGAN:
                // o Rinnegan extraido do Pain guarda "pain" como dono (informativo); qualquer outro dono nao faz sentido
                return eye.owner.isEmpty() || Owners.PAIN.equals(eye.owner) ? eye : new Eye(eye.type, "", eye.origin);
            default: // SHARINGAN, BYAKUGAN
                return eye.owner.isEmpty() ? eye : new Eye(eye.type, "", eye.origin);
        }
    }
}
