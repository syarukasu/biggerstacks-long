/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStorage;

@Mixin(value = InvWrapper.class, remap = false)
public abstract class InvWrapperMixin {
    @Shadow
    public abstract Container getInv();

    @Shadow
    public abstract int getSlotLimit(int slot);

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void insertBeyondWindow(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        Container inv = getInv();
        ItemStack existing = inv.getItem(slot);
        if (LongStorage.hasRoomBeyondWindow(existing, stack.getCount(), getSlotLimit(slot)) && LongStorage.isLong(inv)
                && LongStorage.canStack(existing, stack) && inv.canPlaceItem(slot, stack)) {
            ItemStack rest = LongStorage.insertBeyondWindow(existing, stack, simulate);
            if (!simulate) {
                inv.setChanged();
            }
            cir.setReturnValue(rest);
        }
    }
}
