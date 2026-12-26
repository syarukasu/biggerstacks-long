/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.astral_mekanism;

import mekanism.common.inventory.slot.InputInventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

/** The condenser gets power for what getCount() shows, so it may use no more than that at once. */
@Pseudo
@Mixin(targets = "astral_mekanism.block.blockentity.normalmachine.BEMekanicalMatterCondenser", remap = false)
public abstract class MatterCondenserMixin {
    @Redirect(method = "processItem", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/InputInventorySlot;setEmpty()V"))
    private void useVisible(InputInventorySlot slot) {
        if (LongStacks.hasOverflow(slot.getStack())) {
            slot.getStack().setCount(0);
            slot.onContentsChanged();
        } else {
            slot.setEmpty();
        }
    }
}
