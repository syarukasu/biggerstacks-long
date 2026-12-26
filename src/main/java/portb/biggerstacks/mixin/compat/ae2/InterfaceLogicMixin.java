/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.stacks.GenericStack;
import appeng.helpers.InterfaceLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(value = InterfaceLogic.class, remap = false)
public abstract class InterfaceLogicMixin {
    /** The interface casts what it has to move to an int; it moves the rest in the next steps. */
    @Redirect(method = "updateStorage", at = @At(value = "INVOKE", target = "Lappeng/api/stacks/GenericStack;amount()J"))
    private long moveOneWindow(GenericStack work) {
        return Math.max(-LongStacks.WINDOW, Math.min(work.amount(), LongStacks.WINDOW));
    }
}
