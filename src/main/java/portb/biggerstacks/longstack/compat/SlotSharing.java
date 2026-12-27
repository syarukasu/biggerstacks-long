/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.math.BigInteger;
import java.util.List;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.longstack.LongStacks;

/** Shares one kind of item out between the input slots of a factory. All of them together may hold more than a long. */
public final class SlotSharing {
    private SlotSharing() {
    }

    public static BigInteger total(List<? extends BasicInventorySlot> slots) {
        BigInteger total = BigInteger.ZERO;
        for (BasicInventorySlot slot : slots) {
            total = total.add(BigInteger.valueOf(LongStacks.total(slot.getStack())));
        }
        return total;
    }

    /**
     * Gives every slot the same number of whole recipes, and what is left a recipe at a time from the first slot on.
     * No slot gets more than it may hold. If all of it does not fit, as after a limit was lowered, nothing changes.
     *
     * @param slots  slots that are empty or hold {@code kind}
     * @param needed items per recipe
     */
    public static void share(List<? extends BasicInventorySlot> slots, ItemStack kind, int needed) {
        BigInteger total = total(slots);
        int size = slots.size();
        // At most the largest total of a slot, so it fits a long.
        long share = total.divide(BigInteger.valueOf(size)).longValueExact();
        share -= share % needed;
        long[] amounts = new long[size];
        long[] limits = new long[size];
        BigInteger rest = total;
        for (int i = 0; i < size; i++) {
            limits[i] = Math.max(0, MekanismSlots.limit(slots.get(i), kind));
            amounts[i] = Math.min(share, limits[i]);
            rest = rest.subtract(BigInteger.valueOf(amounts[i]));
        }
        rest = handOut(rest, amounts, limits, needed);
        rest = handOut(rest, amounts, limits, Long.MAX_VALUE);
        if (rest.signum() != 0) {
            return;
        }
        for (int i = 0; i < size; i++) {
            BasicInventorySlot slot = slots.get(i);
            ItemStack stack = slot.getStack();
            if (LongStacks.total(stack) == amounts[i]) {
                continue;
            }
            if (amounts[i] == 0) {
                slot.setEmpty();
            } else if (stack.isEmpty()) {
                slot.setStack(LongStacks.copyWithTotal(kind, amounts[i]));
            } else {
                // Not setStack: it throws for an item whose recipe is gone.
                LongStacks.setTotal(stack, amounts[i]);
                slot.onContentsChanged();
            }
        }
    }

    /** Gives each slot up to {@code portion} more, and returns what is left after that. */
    private static BigInteger handOut(BigInteger rest, long[] amounts, long[] limits, long portion) {
        for (int i = 0; i < amounts.length && rest.signum() > 0; i++) {
            long more = rest.min(BigInteger.valueOf(Math.min(portion, limits[i] - amounts[i]))).longValueExact();
            amounts[i] += more;
            rest = rest.subtract(BigInteger.valueOf(more));
        }
        return rest;
    }
}
