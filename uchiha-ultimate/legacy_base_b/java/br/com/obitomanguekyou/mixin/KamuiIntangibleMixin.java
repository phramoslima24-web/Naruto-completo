package br.com.obitomanguekyou.mixin;

import br.com.obitomanguekyou.ObitoRules;
import net.mcreator.narutoto.network.NarutotoModVariables.PlayerVariables;
import net.mcreator.narutoto.procedures.KamuiIntangibleJutsuProcedure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Kamui liberado: qualquer Mangekyou ativo (forma 2 ou maior) vale como o Mangekyou do Obito. */
@Mixin(value = KamuiIntangibleJutsuProcedure.class, remap = false)
public abstract class KamuiIntangibleMixin {

    @Redirect(method = "execute", at = @At(value = "FIELD",
        target = "Lnet/mcreator/narutoto/network/NarutotoModVariables$PlayerVariables;if_sharigan:D",
        opcode = Opcodes.GETFIELD), require = 0)
    private static double obitoManguekyou$kamuiForm(PlayerVariables vars) {
        return ObitoRules.kamuiForm(vars);
    }
}
