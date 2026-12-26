/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.util.ConfigMenuInventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

/** Shows the amounts of an interface in its menu, and brings them back from there. */
@Mixin(value = ConfigMenuInventory.class, remap = false)
public abstract class ConfigMenuInventoryMixin implements InternalInventory {
    @Shadow
    @Final
    private GenericStackInv inv;

    @Inject(method = "getStackInSlot", at = @At("HEAD"), cancellable = true)
    private void showLongStack(int slot, CallbackInfoReturnable<ItemStack> cir) {
        GenericStack stack = inv.getStack(slot);
        if (stack != null && stack.amount() > LongStacks.WINDOW && stack.what() instanceof AEItemKey item
                && inv.getMode() != GenericStackInv.Mode.CONFIG_TYPES) {
            cir.setReturnValue(LongStacks.view(item.toStack(), stack.amount()));
        }
    }

    @Inject(method = "convertToSuitableStack", at = @At("RETURN"), cancellable = true)
    private void readLongStack(ItemStack stack, CallbackInfoReturnable<GenericStack> cir) {
        GenericStack converted = cir.getReturnValue();
        if (converted == null || !(converted.what() instanceof AEItemKey)) {
            return;
        }
        GenericStack wrapped = GenericStack.unwrapItemStack(stack);
        long amount = wrapped != null ? wrapped.amount() : LongStacks.total(stack);
        if (amount > LongStacks.WINDOW) {
            cir.setReturnValue(new GenericStack(converted.what(), amount));
        }
    }

    @Inject(method = "setItemDirect", at = @At("RETURN"))
    private void noteStored(int slot, ItemStack stack, CallbackInfo ci) {
        LongStacks.stored(stack, this);
    }

    // The default puts back a copy of the shown stack, which lacks what an int cannot show.
    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        GenericStack stack = inv.getStack(slot);
        if (stack == null || stack.amount() <= LongStacks.WINDOW || amount <= 0 || !(stack.what() instanceof AEItemKey item)) {
            return InternalInventory.super.extractItem(slot, amount, simulate);
        }
        int taken = Math.min(amount, LongStacks.WINDOW);
        if (!simulate) {
            inv.setStack(slot, new GenericStack(item, stack.amount() - taken));
        }
        return item.toStack(taken);
    }
}
