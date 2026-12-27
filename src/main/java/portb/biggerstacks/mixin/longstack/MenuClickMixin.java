/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.Set;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.BulkCraft;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/** Clicks on slots, in long arithmetic wherever more than the window is involved; all others stay vanilla. */
@Mixin(AbstractContainerMenu.class)
public abstract class MenuClickMixin {
    @Shadow
    @Final
    public NonNullList<Slot> slots;
    @Shadow
    private int quickcraftType;
    @Shadow
    private int quickcraftStatus;
    @Shadow
    @Final
    private Set<Slot> quickcraftSlots;

    @Shadow
    public abstract ItemStack getCarried();

    @Shadow
    public abstract void setCarried(ItemStack stack);

    @Shadow
    protected abstract void resetQuickCraft();

    @Shadow
    public abstract boolean canDragTo(Slot slot);

    @Shadow
    public abstract boolean canTakeItemForPickAll(ItemStack stack, Slot slot);

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void longClick(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        boolean handled = false;
        if (type == ClickType.QUICK_CRAFT) {
            handled = quickcraftStatus == 1 && AbstractContainerMenu.getQuickcraftHeader(button) == 2 && biggerstacks$drag();
        } else if (quickcraftStatus == 0 && slotId >= 0 && slotId < slots.size()) {
            if (type == ClickType.PICKUP && (button == 0 || button == 1)) {
                handled = biggerstacks$pickup(slots.get(slotId), button == 0, player);
            } else if (type == ClickType.SWAP) {
                // Mods that sort inventories use more than the number keys. A slot that does not exist, which only a
                // broken client can ask for, makes vanilla throw or lose the item.
                handled = button < 0 || button >= player.getInventory().getContainerSize()
                        || biggerstacks$swap(slots.get(slotId), player.getInventory().getItem(button));
            } else if (type == ClickType.CLONE && player.getAbilities().instabuild && getCarried().isEmpty()
                    && LongStacks.limit(slots.get(slotId).getItem()) > LongStacks.WINDOW) {
                ItemStack stack = slots.get(slotId).getItem();
                setCarried(LongStacks.full(stack, stack.getMaxStackSize()));
                handled = true;
            } else if (type == ClickType.QUICK_MOVE && (button == 0 || button == 1)) {
                handled = BulkCraft.shiftClick((AbstractContainerMenu) (Object) this, slotId, player);
            }
        }
        if (handled) {
            ci.cancel();
        }
    }

    @Unique
    private boolean biggerstacks$pickup(Slot slot, boolean all, Player player) {
        ItemStack inSlot = slot.getItem();
        ItemStack cursor = getCarried();
        boolean same = !inSlot.isEmpty() && ItemStack.isSameItemSameTags(inSlot, cursor);
        long inserted = all ? LongStacks.total(cursor) : 1;
        if (!LongStacks.hasOverflow(inSlot) && !LongStacks.hasOverflow(cursor)
                && !(same && inSlot.getCount() + inserted > LongStacks.WINDOW)) {
            return false;
        }

        if (cursor.isEmpty()) {
            if (slot.mayPickup(player)) {
                long total = LongStacks.total(inSlot);
                ItemStack taken = LongStacks.take(slot, all ? total : total - total / 2);
                setCarried(taken);
                slot.onTake(player, taken);
            }
        } else if (inSlot.isEmpty() || same) {
            if (!slot.mayPlace(cursor)) {
                // Output slots only ever give their items, which vanilla does up to the window.
                return !same;
            }
            long moved = Math.min(inserted, LongStorage.limit(slot, cursor) - LongStacks.total(inSlot));
            if (moved > 0) {
                if (inSlot.isEmpty()) {
                    slot.setByPlayer(LongStacks.split(cursor, moved));
                } else {
                    LongStacks.shrink(cursor, moved);
                    LongStacks.grow(inSlot, moved);
                    slot.setByPlayer(inSlot);
                }
                setCarried(cursor.isEmpty() ? ItemStack.EMPTY : cursor);
            }
        } else if (LongStacks.total(cursor) <= LongStorage.limit(slot, cursor)) {
            return false; // vanilla swaps the two stacks as they are
        }
        slot.setChanged();
        return true;
    }

    /** Number keys swap whole stacks, so only a slot that cannot hold the hotbar stack needs care. */
    @Unique
    private boolean biggerstacks$swap(Slot slot, ItemStack hotbar) {
        if (!LongStacks.hasOverflow(hotbar)) {
            return false;
        }
        long limit = LongStorage.limit(slot, hotbar);
        if (LongStacks.total(hotbar) <= limit) {
            return false;
        }
        if (slot.getItem().isEmpty() && slot.mayPlace(hotbar)) {
            slot.setByPlayer(LongStacks.split(hotbar, limit));
        }
        return true;
    }

    /** The end of a creative player's drag with the middle button, which fills every slot. */
    @Unique
    private boolean biggerstacks$clone(ItemStack cursor) {
        if (LongStacks.limit(cursor) <= LongStacks.WINDOW) {
            return false;
        }
        for (Slot slot : quickcraftSlots) {
            if (AbstractContainerMenu.canItemQuickReplace(slot, cursor, true) && slot.mayPlace(cursor) && canDragTo(slot)) {
                slot.setByPlayer(LongStacks.copyWithTotal(cursor, LongStorage.limit(slot, cursor)));
            }
        }
        // Vanilla takes what it gave from the cursor, which is always more than was there.
        setCarried(ItemStack.EMPTY);
        resetQuickCraft();
        return true;
    }

    /** The end of a drag over several slots. */
    @Unique
    private boolean biggerstacks$drag() {
        ItemStack cursor = getCarried();
        long total = LongStacks.total(cursor);
        int size = quickcraftSlots.size();
        if (cursor.isEmpty() || size < 2) {
            return false;
        }
        if (quickcraftType == 2) {
            return biggerstacks$clone(cursor);
        }
        long each = quickcraftType == 0 ? total / size : 1;
        boolean large = LongStacks.hasOverflow(cursor);
        for (Slot slot : quickcraftSlots) {
            large |= LongStacks.total(slot.getItem()) > LongStacks.WINDOW - each;
        }
        if (!large) {
            return false;
        }
        for (Slot slot : quickcraftSlots) {
            if (!AbstractContainerMenu.canItemQuickReplace(slot, cursor, true) || !slot.mayPlace(cursor) || !canDragTo(slot)) {
                continue;
            }
            ItemStack inSlot = slot.getItem();
            long moved = Math.min(Math.min(each, LongStacks.total(cursor)), LongStorage.limit(slot, cursor) - LongStacks.total(inSlot));
            if (moved <= 0) {
                continue;
            }
            if (inSlot.isEmpty()) {
                slot.setByPlayer(LongStacks.split(cursor, moved));
            } else {
                LongStacks.shrink(cursor, moved);
                LongStacks.grow(inSlot, moved);
                slot.setByPlayer(inSlot);
            }
            if (cursor.isEmpty()) {
                break;
            }
        }
        setCarried(cursor.isEmpty() ? ItemStack.EMPTY : cursor);
        resetQuickCraft();
        return true;
    }

    /** A double click: vanilla filled the cursor's window, this goes on from there. */
    @Inject(method = "doClick", at = @At("RETURN"))
    private void collectBeyondWindow(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        ItemStack cursor = getCarried();
        if (type != ClickType.PICKUP_ALL || slotId < 0 || slotId >= slots.size() || cursor.getCount() < LongStacks.WINDOW) {
            return;
        }
        Slot clicked = slots.get(slotId);
        if (clicked.hasItem() && clicked.mayPickup(player)) {
            return;
        }
        long limit = LongStacks.limit(cursor);
        for (Slot slot : slots) {
            ItemStack inSlot = slot.getItem();
            long moved = Math.min(LongStacks.total(inSlot), limit - LongStacks.total(cursor));
            if (moved > 0 && ItemStack.isSameItemSameTags(inSlot, cursor) && slot.mayPickup(player)
                    && slot.allowModification(player) && canTakeItemForPickAll(cursor, slot)) {
                ItemStack taken = LongStacks.take(slot, moved);
                LongStacks.grow(cursor, LongStacks.total(taken));
                slot.onTake(player, taken);
            }
        }
    }

    @Inject(method = "moveItemStackTo", at = @At("HEAD"), cancellable = true)
    private void moveLongStack(ItemStack stack, int start, int end, boolean reverse, CallbackInfoReturnable<Boolean> cir) {
        // A stack that only shows a slot's content is not what the caller would shrink; let it move a window.
        if (LongStacks.limit(stack) <= LongStacks.WINDOW || LongStacks.isView(stack)) {
            return;
        }
        boolean moved = false;
        for (int n = 0; n < end - start && !stack.isEmpty(); n++) {
            Slot slot = slots.get(reverse ? end - 1 - n : start + n);
            ItemStack inSlot = slot.getItem();
            if (!inSlot.isEmpty() && inSlot != stack && ItemStack.isSameItemSameTags(stack, inSlot)) {
                long amount = Math.min(LongStacks.total(stack), LongStorage.limit(slot, stack) - LongStacks.total(inSlot));
                if (amount > 0) {
                    LongStacks.shrink(stack, amount);
                    LongStacks.put(slot, stack, amount);
                    slot.setChanged();
                    moved = true;
                }
            }
        }
        for (int n = 0; n < end - start && !stack.isEmpty(); n++) {
            Slot slot = slots.get(reverse ? end - 1 - n : start + n);
            if (slot.getItem().isEmpty() && slot.mayPlace(stack)) {
                slot.setByPlayer(LongStacks.split(stack, LongStorage.limit(slot, stack)));
                slot.setChanged();
                moved = true;
                break;
            }
        }
        cir.setReturnValue(moved);
    }
}
