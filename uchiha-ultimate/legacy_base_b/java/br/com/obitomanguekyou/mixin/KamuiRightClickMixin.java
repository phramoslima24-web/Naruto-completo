package br.com.obitomanguekyou.mixin;

import br.com.obitomanguekyou.ObitoRules;
import net.mcreator.narutoto.network.NarutotoModVariables.PlayerVariables;
import net.mcreator.narutoto.procedures.KamuiRightClickProcedure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Kamui liberado: qualquer Mangekyou ativo (forma 2 ou maior) vale como o Mangekyou do Obito. */
@Mixin(value = KamuiRightClickProcedure.class, remap = false)
public abstract class KamuiRightClickMixin {
    @Redirect(method = "execute", at = @At(value = "FIELD",
        target = "Lnet/mcreator/narutoto/network/NarutotoModVariables$PlayerVariables;mangekyo_owner:Ljava/lang/String;",
        opcode = Opcodes.GETFIELD), require = 0)
    private static String obitoManguekyou$kamuiOwner(PlayerVariables vars) {
        return ObitoRules.kamuiOwner(vars);
    }

    @Redirect(method = "execute", at = @At(value = "FIELD",
        target = "Lnet/mcreator/narutoto/network/NarutotoModVariables$PlayerVariables;if_sharigan:D",
        opcode = Opcodes.GETFIELD), require = 0)
    private static double obitoManguekyou$kamuiForm(PlayerVariables vars) {
        return ObitoRules.kamuiForm(vars);
    }
}
