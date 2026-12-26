/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import java.util.function.BiPredicate;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;
import portb.biggerstacks.longstack.compat.MekanismSlots;

/** All of Mekanism's machines keep, take and add items through this class. */
@Mixin(value = BasicInventorySlot.class, remap = false)
public abstract class BasicInventorySlotMixin {
    @Shadow
    protected ItemStack current;
    @Shadow
    @Final
    private BiPredicate<ItemStack, AutomationType> canInsert;

    @Shadow
    public abstract boolean isItemValid(ItemStack stack);

    @Shadow
    public abstract void onContentsChanged();

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void insertBeyondWindow(ItemStack stack, Action action, AutomationType automation, CallbackInfoReturnable<ItemStack> cir) {
        if ((long) current.getCount() + stack.getCount() <= LongStacks.WINDOW || current.isEmpty() || !LongStorage.canStack(current, stack)) {
            return;
        }
        long limit = MekanismSlots.limit((BasicInventorySlot) (Object) this, stack);
        if (limit <= LongStacks.WINDOW || limit <= LongStacks.total(current) || !isItemValid(stack) || !canInsert.test(stack, automation)) {
            return;
        }
        int count = stack.getCount();
        int moved = (int) Math.min(count, limit - LongStacks.total(current));
        if (action.execute()) {
            LongStacks.grow(current, moved);
            onContentsChanged();
        }
        cir.setReturnValue(stack.copyWithCount(count - moved));
    }

    // Slots copy what they are given; the copy has to take over the overflow.
    @Redirect(method = "setStack(Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;", remap = true))
    private ItemStack keepOverflow(ItemStack stack) {
        return LongStacks.copyToKeep(current, stack, this);
    }

    // Taking all that getCount() showed leaves the overflow instead of an empty slot.
    @Inject(method = "setStackSize", at = @At("HEAD"), cancellable = true)
    private void keepRest(int amount, Action action, CallbackInfoReturnable<Integer> cir) {
        if (amount <= 0 && LongStacks.hasOverflow(current)) {
            if (action.execute()) {
                current.setCount(0);
                onContentsChanged();
            }
            cir.setReturnValue(0);
        }
    }
}
