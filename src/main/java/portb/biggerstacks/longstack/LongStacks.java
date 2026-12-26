/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.util.ItemStackSizeHelper;

/**
 * Stacks of up to {@link Long#MAX_VALUE} items.
 * <p>
 * {@code ItemStack.getCount()} stays an int, because every mod is compiled against it. A larger stack shows a
 * <i>window</i> of {@link #WINDOW} items there and keeps the rest as <i>overflow</i>. Int code works on the window:
 * what it takes is refilled from the overflow, and since the window is full it never tries to add to such a stack.
 * <p>
 * {@code copy()} copies the window only, so int code can never duplicate the overflow. When a copy replaces the stack
 * it was made from (copy, change, put back) the overflow moves over to it, see {@link #placed}.
 */
public final class LongStacks {
    /** Upstream's largest stack size, chosen so that two of them still add up within an int. */
    public static final int WINDOW = 1073741823;

    private LongStacks() {
    }

    private static LongStackAccess access(ItemStack stack) {
        return (LongStackAccess) (Object) stack;
    }

    /** The most items a stack of this kind may hold. */
    public static long limit(ItemStack stack) {
        return ItemStackSizeHelper.getLongStackSize(stack);
    }

    public static long overflow(ItemStack stack) {
        StackData data = access(stack).biggerstacks$getData();
        return data == null ? 0 : data.overflow;
    }

    public static boolean hasOverflow(ItemStack stack) {
        return overflow(stack) > 0;
    }

    /** The real number of items. */
    public static long total(ItemStack stack) {
        return stack.getCount() + overflow(stack);
    }

    public static void setTotal(ItemStack stack, long total) {
        if (stack == ItemStack.EMPTY) {
            return;
        }
        LongStackAccess access = access(stack);
        StackData data = access.biggerstacks$getData();
        long overflow = Math.max(0, total - WINDOW);
        if (overflow > 0) {
            if (data == null) {
                data = new StackData();
                access.biggerstacks$setData(data);
            }
            data.origin = null;
            data.originOverflow = 0;
        }
        if (data != null) {
            data.overflow = overflow;
        }
        access.biggerstacks$setRawCount((int) (Math.max(0, total) - overflow));
    }

    public static void grow(ItemStack stack, long amount) {
        long total = total(stack);
        setTotal(stack, amount > Long.MAX_VALUE - total ? Long.MAX_VALUE : total + amount);
    }

    public static void shrink(ItemStack stack, long amount) {
        setTotal(stack, total(stack) - amount);
    }

    /** Like {@code ItemStack.split}, for any amount. */
    public static ItemStack split(ItemStack stack, long amount) {
        long taken = Math.min(amount, total(stack));
        if (taken <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack result = copyWithTotal(stack, taken);
        shrink(stack, taken);
        return result;
    }

    public static ItemStack copyWithTotal(ItemStack stack, long total) {
        if (stack.isEmpty() || total <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        access(copy).biggerstacks$setData(null);
        setTotal(copy, total);
        return copy;
    }

    /** A copy with the overflow, for showing and comparing. Putting it anywhere would duplicate the items. */
    public static ItemStack snapshot(ItemStack stack) {
        return hasOverflow(stack) ? copyWithTotal(stack, total(stack)) : stack.copy();
    }

    /** Whether two stacks with the same int count also hold the same number of items; a copy equals its origin. */
    public static boolean sameOverflow(ItemStack a, ItemStack b) {
        return overflow(a) == overflow(b) || isCopyOf(a, b) || isCopyOf(b, a);
    }

    private static boolean isCopyOf(ItemStack copy, ItemStack stack) {
        StackData data = access(copy).biggerstacks$getData();
        return data != null && data.overflow == 0 && data.origin == stack && data.originOverflow == overflow(stack);
    }

    /** Called when {@code stack} takes the place of {@code old} in a list, a menu's cursor or an item entity. */
    public static void placed(ItemStack old, ItemStack stack, Object owner) {
        if (old == stack) {
            return;
        }
        StackData oldData = access(old).biggerstacks$getData();
        StackData data = access(stack).biggerstacks$getData();
        if (oldData == null && data == null) {
            return;
        }
        if (oldData != null && oldData.overflow > 0) {
            if (data != null && data.origin == old && stack != ItemStack.EMPTY) {
                long rest = data.originOverflow;
                oldData.overflow = 0;
                setTotal(stack, Math.max(0, access(stack).biggerstacks$getRawCount()) + rest);
            } else if (oldData.owner == owner) {
                oldData.owner = null;
            }
        }
        if (data != null && data.overflow > 0) {
            data.owner = owner;
            data.placements++;
        }
    }
}
