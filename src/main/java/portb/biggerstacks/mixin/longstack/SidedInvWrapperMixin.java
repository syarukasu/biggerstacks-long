/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStorage;
import portb.biggerstacks.longstack.SidedInvWrapperAccess;

@Mixin(value = SidedInvWrapper.class, remap = false)
public abstract class SidedInvWrapperMixin implements SidedInvWrapperAccess {
    @Shadow
    @Final
    protected WorldlyContainer inv;
    @Shadow
    @Final
    protected Direction side;

    @Shadow
    public abstract int getSlotLimit(int slot);

    @Override
    public Container biggerstacks$getInv() {
        return inv;
    }

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void insertBeyondWindow(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        int index = SidedInvWrapper.getSlot(inv, slot, side);
        if (index < 0 || !LongStorage.isLong(inv)) {
            return;
        }
        ItemStack existing = inv.getItem(index);
        if (LongStorage.hasRoomBeyondWindow(existing, stack.getCount(), getSlotLimit(slot)) && LongStorage.canStack(existing, stack)
                && inv.canPlaceItemThroughFace(index, stack, side) && inv.canPlaceItem(index, stack)) {
            ItemStack rest = LongStorage.insertBeyondWindow(existing, stack, simulate);
            if (!simulate) {
                inv.setChanged();
            }
            cir.setReturnValue(rest);
        }
    }
}
