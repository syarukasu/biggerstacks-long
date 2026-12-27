/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.menu.AEBaseMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;
import portb.biggerstacks.longstack.compat.Ae2Slots;

@Mixin(AEBaseMenu.class)
public abstract class AEBaseMenuMixin extends AbstractContainerMenu {
    private AEBaseMenuMixin() {
        super(null, 0);
    }

    // AE2 would spread a long stack over the slots of an interface, a window for each.
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void storeLongStack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (player.level().isClientSide || slot.container != player.getInventory() || !LongStacks.hasOverflow(stack) || !slot.mayPickup(player)) {
            return;
        }
        long total = LongStacks.total(stack);
        long rest = total;
        for (boolean empty : new boolean[]{false, true}) {
            for (Slot target : slots) {
                if (rest > 0 && Ae2Slots.isStorage(target) && target.hasItem() != empty && target.mayPlace(stack)
                        && (empty || ItemStack.isSameItemSameTags(target.getItem(), stack))) {
                    long moved = Math.min(rest, LongStorage.limit(target, stack) - LongStacks.total(target.getItem()));
                    if (moved > 0) {
                        LongStacks.put(target, stack, moved);
                        rest -= moved;
                    }
                }
            }
        }
        if (rest < total) {
            ItemStack taken = LongStacks.take(slot, total - rest);
            slot.onTake(player, taken);
            broadcastChanges();
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    // AE2 moves a copy of the shown stack and then writes that copy back.
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void takeLongStack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot slot = slots.get(index);
        if (player.level().isClientSide || !Ae2Slots.isStorage(slot) || !LongStacks.hasOverflow(slot.getItem())) {
            return;
        }
        if (slot.mayPickup(player)) {
            ItemStack prototype = slot.getItem().copy();
            long before = LongStacks.total(slot.getItem());
            ItemStack taken = LongStacks.take(slot, Long.MAX_VALUE);
            player.getInventory().add(taken);
            long remaining = LongStacks.total(taken);
            if (!taken.isEmpty()) {
                slot.set(taken);
            }
            if (remaining < before) {
                slot.onTake(player, LongStacks.copyWithTotal(prototype, before - remaining));
            }
            broadcastChanges();
        }
        cir.setReturnValue(ItemStack.EMPTY);
    }
}
