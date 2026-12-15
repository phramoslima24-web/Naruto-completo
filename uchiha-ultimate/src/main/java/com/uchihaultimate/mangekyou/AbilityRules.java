package com.uchihaultimate.mangekyou;

import com.uchihaultimate.core.EyeData;
import com.uchihaultimate.eyes.Eye;
import com.uchihaultimate.eyes.EyeType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Regra UNICA (servidor e cliente) de quais habilidades os olhos concedem. Cada olho Mangekyou/Eterno concede os poderes
 * ORIGINAIS do seu dono (tabela {@link Implant}); habilidades presas a um lado (Rewind = esquerdo, Time Stop = direito,
 * Izanagi/Izanami esquerdo/direito) so valem se o olho DAQUELE lado for do dono. Olhos mistos (Itachi + Obito...) somam.
 * O Rinne Sharingan (permanente depois de liberado) concede os poderes do Rinne.
 */
public final class AbilityRules {
    private AbilityRules() {}

    /** Implante (dono) de um olho, ou null se o olho nao concede Mangekyou. Eterno sem dono conhecido = Itachi. */
    public static Implant implantOf(Eye eye) {
        if (!EyeData.isMangekyouEye(eye)) return null;
        Implant i = Implant.byId(eye.owner);
        if (i != null && i != Implant.RINNE) return i;
        return eye.type == EyeType.ETERNAL ? Implant.ITACHI : null;
    }

    public static List<Implant> implants(Eye left, Eye right, boolean rinne) {
        Set<Implant> out = new LinkedHashSet<>();
        Implant l = implantOf(left), r = implantOf(right);
        if (l != null) out.add(l);
        if (r != null) out.add(r);
        if (rinne) out.add(Implant.RINNE);
        return new ArrayList<>(out);
    }

    private static boolean grants(Implant i, Ability a, int sideBit) {
        return i != null && i.allows(a) && (a.eye == Ability.Eye.ANY || a.eye == sideBit);
    }

    public static boolean owns(Eye left, Eye right, boolean rinne, Ability a) {
        if (rinne && Implant.RINNE.allows(a)) return true;
        return grants(implantOf(left), a, Ability.Eye.LEFT) || grants(implantOf(right), a, Ability.Eye.RIGHT);
    }

    /** Ao menos um olho de origem da habilidade ainda enxerga (o Rinne nao depende de olho). */
    public static boolean hasSeeingSource(Eye left, Eye right, boolean rinne, int blindMask, Ability a) {
        if (rinne && Implant.RINNE.allows(a)) return true;
        if ((blindMask & 1) == 0 && grants(implantOf(left), a, Ability.Eye.LEFT)) return true;
        return (blindMask & 2) == 0 && grants(implantOf(right), a, Ability.Eye.RIGHT);
    }

    /** Uniao das habilidades, sem repetir, na ordem dos olhos (esquerdo, direito, Rinne). */
    public static List<Ability> abilities(Eye left, Eye right, boolean rinne) {
        Set<Ability> out = new LinkedHashSet<>();
        for (Ability a : Ability.values()) {
            if (owns(left, right, rinne, a)) out.add(a);
        }
        return new ArrayList<>(out);
    }
}
