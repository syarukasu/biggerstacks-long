/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.helpers.externalstorage.GenericStackItemStorage;
import com.google.common.primitives.Ints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(value = GenericStackItemStorage.class, remap = false)
public abstract class GenericStackItemStorageMixin {
    /** Pipes and machines see a full stack, not Integer.MAX_VALUE, which overflows as soon as they add to it. */
    @Redirect(method = {"getStackInSlot", "getSlotLimit"}, at = @At(value = "INVOKE", target = "Lcom/google/common/primitives/Ints;saturatedCast(J)I"))
    private int showWindow(long amount) {
        return Math.min(Ints.saturatedCast(amount), LongStacks.WINDOW);
    }
}
