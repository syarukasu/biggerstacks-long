/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import java.util.List;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.util.StackUtils;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;
import portb.biggerstacks.longstack.compat.MekanismSlots;

@Mixin(value = StackUtils.class, remap = false)
public abstract class StackUtilsMixin {
    /** Machines crafted together combine their contents; Mekanism adds up what an int shows of them. */
    @Inject(method = "merge(Ljava/util/List;Ljava/util/List;Ljava/util/List;)V", at = @At("HEAD"))
    private static void mergeLongStacks(List<IInventorySlot> orig, List<IInventorySlot> toAdd, List<ItemStack> rejects, CallbackInfo ci) {
        for (int i = 0; i < Math.min(orig.size(), toAdd.size()); i++) {
            ItemStack into = orig.get(i).getStack();
            ItemStack from = toAdd.get(i).getStack();
            if (orig.get(i) instanceof BasicInventorySlot slot && LongStorage.canStack(into, from)
                    && LongStacks.total(into) > LongStacks.WINDOW - (long) from.getCount()) {
                long moved = Math.min(LongStacks.total(from), MekanismSlots.limit(slot, into) - LongStacks.total(into));
                if (moved > 0) {
                    LongStacks.grow(into, moved);
                    LongStacks.shrink(from, moved);
                }
            }
        }
    }
}
