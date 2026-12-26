/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

@Mixin(value = ItemStackHandler.class, remap = false)
public abstract class ItemStackHandlerLongMixin {
    @Shadow
    protected NonNullList<ItemStack> stacks;

    @Shadow
    protected abstract void onContentsChanged(int slot);

    @Shadow
    protected abstract int getStackLimit(int slot, ItemStack stack);

    @Shadow
    public abstract boolean isItemValid(int slot, ItemStack stack);

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void insertBeyondWindow(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (stack.isEmpty() || slot < 0 || slot >= stacks.size() || stacks.get(slot).getCount() < LongStacks.WINDOW) {
            return;
        }
        ItemStack existing = stacks.get(slot);
        if (LongStorage.hasRoomBeyondWindow(existing, getStackLimit(slot, stack)) && LongStorage.isLong((ItemStackHandler) (Object) this)
                && LongStorage.canStack(existing, stack) && isItemValid(slot, stack)) {
            ItemStack rest = LongStorage.insertBeyondWindow(existing, stack, simulate);
            if (!simulate) {
                onContentsChanged(slot);
            }
            cir.setReturnValue(rest);
        }
    }

    // Vanilla hands out the stored stack itself when all of it is asked for, and all is only the window here.
    @Inject(method = "extractItem", at = @At("HEAD"), cancellable = true)
    private void extractOneWindow(int slot, int amount, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (amount < LongStacks.WINDOW || slot < 0 || slot >= stacks.size() || !LongStacks.hasOverflow(stacks.get(slot))) {
            return;
        }
        ItemStack existing = stacks.get(slot);
        if (simulate) {
            cir.setReturnValue(existing.copyWithCount(LongStacks.WINDOW));
        } else {
            ItemStack taken = existing.split(LongStacks.WINDOW);
            onContentsChanged(slot);
            cir.setReturnValue(taken);
        }
    }
}
