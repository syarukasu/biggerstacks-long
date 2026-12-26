/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import portb.biggerstacks.longstack.BulkCraft;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin implements BulkCraft.Grid {
    @Shadow
    @Final
    private CraftingContainer craftSlots;

    @Override
    public CraftingContainer biggerstacks$getGrid() {
        return craftSlots;
    }

    /** An ingredient that comes back replaces its stack, to which vanilla added what getCount() shows. */
    @ModifyArg(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/CraftingContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack keepOverflow(int index, ItemStack back) {
        ItemStack old = craftSlots.getItem(index);
        if (LongStacks.hasOverflow(old) && ItemStack.isSameItemSameTags(old, back)) {
            LongStacks.grow(back, LongStacks.overflow(old));
            LongStacks.setTotal(old, old.getCount());
        }
        return back;
    }
}
