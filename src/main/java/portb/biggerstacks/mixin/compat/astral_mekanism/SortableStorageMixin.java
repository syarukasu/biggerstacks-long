/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.astral_mekanism;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import mekanism.common.inventory.slot.BasicInventorySlot;
import portb.biggerstacks.longstack.compat.MekanismSlots;

/** This storage moves what getCount() shows to its outputs, and then empties the input. */
@Pseudo
@Mixin(targets = "astral_mekanism.block.blockentity.storage.BEItemSortableStorage", remap = false)
public abstract class SortableStorageMixin {
    @Redirect(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lastral_mekanism/block/blockentity/elements/slot/paged/PagedInputInventorySlot;setEmpty()V"))
    private void useVisible(@org.spongepowered.asm.mixin.injection.Coerce BasicInventorySlot slot) {
        MekanismSlots.useVisible(slot);
    }
}
