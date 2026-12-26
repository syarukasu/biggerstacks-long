/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.astral_mekanism;

import mekanism.api.inventory.IInventorySlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

/** Astral Mekanism's assemblicators share out what getCount() shows; what it does not show has to stay in its slot. */
@Pseudo
@Mixin(targets = {
        "astral_mekanism.block.blockentity.normalmachine.BEEssentialFormulaicAssemblicator",
        "astral_mekanism.block.blockentity.basemachine.BETickWorkFormulaicAssemblicator"
}, remap = false)
public abstract class AssemblicatorMixin {
    @Redirect(method = "runSort", at = @At(value = "INVOKE",
            target = "Lmekanism/api/inventory/IInventorySlot;setStack(Lnet/minecraft/world/item/ItemStack;)V"))
    private void keepOverflow(IInventorySlot slot, ItemStack stack) {
        ItemStack current = slot.getStack();
        long hidden = current.isEmpty() ? 0 : LongStacks.total(current) - current.getCount();
        slot.setStack(LongStacks.copyWithTotal(stack, hidden + stack.getCount()));
    }
}
