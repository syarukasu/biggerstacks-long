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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

@Mixin(HopperBlockEntity.class)
public abstract class HopperMixin {
    @Shadow
    private static boolean canPlaceItemInContainer(Container container, ItemStack stack, int slot, Direction side) {
        throw new AssertionError();
    }

    @Shadow
    public static ItemStack addItem(Container from, Container to, ItemStack stack, Direction side) {
        throw new AssertionError();
    }

    @Inject(method = "tryMoveInItem", at = @At("HEAD"), cancellable = true)
    private static void insertBeyondWindow(Container from, Container to, ItemStack stack, int slot, Direction side, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack existing = to.getItem(slot);
        if (LongStorage.hasRoomBeyondWindow(existing, stack.getCount(), to.getMaxStackSize()) && LongStorage.isLong(to)
                && LongStorage.canStack(existing, stack) && canPlaceItemInContainer(to, stack, slot, side)) {
            ItemStack rest = LongStorage.insertBeyondWindow(existing, stack, false);
            to.setChanged();
            cir.setReturnValue(rest);
        }
    }

    @Inject(method = "isFullContainer", at = @At("RETURN"), cancellable = true)
    private static void lookBeyondWindow(Container container, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !LongStorage.isLong(container)) {
            return;
        }
        int size = container instanceof WorldlyContainer worldly ? worldly.getSlotsForFace(side).length : container.getContainerSize();
        for (int i = 0; i < size; i++) {
            int slot = container instanceof WorldlyContainer worldly ? worldly.getSlotsForFace(side)[i] : i;
            if (LongStorage.hasRoomBeyondWindow(container.getItem(slot), 1, container.getMaxStackSize())) {
                cir.setReturnValue(false);
                return;
            }
        }
    }

    // Vanilla works on a copy and removes the entity once that is stored; the copy lacks the overflow.
    @Inject(method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z", at = @At("HEAD"), cancellable = true)
    private static void takeOneWindow(Container container, ItemEntity entity, CallbackInfoReturnable<Boolean> cir) {
        ItemStack stack = entity.getItem();
        if (LongStacks.hasOverflow(stack)) {
            ItemStack rest = addItem(null, container, stack.split(LongStacks.WINDOW), null);
            LongStacks.grow(stack, rest.getCount());
            cir.setReturnValue(false);
        }
    }
}
