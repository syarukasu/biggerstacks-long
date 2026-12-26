/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.helpers.externalstorage.GenericStackInv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(value = GenericStackInv.class, remap = false)
public abstract class GenericStackInvLongMixin {
    /** The amounts in here are longs; only the stack size of the item kept them within an int. */
    @Inject(method = "getMaxAmount", at = @At("RETURN"), cancellable = true)
    private void allowLongAmounts(AEKey key, CallbackInfoReturnable<Long> cir) {
        if (cir.getReturnValueJ() == LongStacks.WINDOW && key instanceof AEItemKey item) {
            cir.setReturnValue(LongStacks.limit(item.getReadOnlyStack()));
        }
    }
}
