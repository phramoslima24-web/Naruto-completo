package br.com.uchihaultimate.kamui;

import java.util.Map;
import java.util.WeakHashMap;
import net.mcreator.narutoto.network.NarutotoModVariables.PlayerVariables;

/** Kamui so e liberado depois do desbloqueio permanente do Mangekyou Eterno. */
public final class KamuiRules {
    private KamuiRules() {}
    private static final Map<Object, Boolean> EMS = new WeakHashMap<>();

    public static synchronized void update(Object vars, boolean unlocked) {
        if (vars != null) EMS.put(vars, unlocked);
    }
    private static synchronized boolean hasEms(PlayerVariables vars) {
        if (vars == null) return false;
        // Mantem o Kamui nativo do proprio Obito; todos os EMS tambem recebem o Kamui.
        return Boolean.TRUE.equals(EMS.get(vars))
                || (vars.if_sharigan >= 2.0D && "obito".equalsIgnoreCase(vars.mangekyo_owner));
    }
    public static double kamuiForm(PlayerVariables vars) {
        return hasEms(vars) ? 2.0D : vars.if_sharigan;
    }
    public static String kamuiOwner(PlayerVariables vars) {
        return hasEms(vars) ? "obito" : vars.mangekyo_owner;
    }
}
