/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/** For mods that sort inventories: they count in ints, empty all slots and put back what they counted. */
public final class SortingMods {
    private static final BigInteger WINDOW = BigInteger.valueOf(LongStacks.WINDOW);

    /** All of one item, and how many stacks it was. */
    private static final class Kind {
        final ItemStack item;
        BigInteger total = BigInteger.ZERO;
        int stacks;

        Kind(ItemStack item) {
            this.item = item;
        }
    }

    private SortingMods() {
    }

    private static List<Kind> kinds(Iterable<ItemStack> stacks) {
        List<Kind> kinds = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            Kind kind = kinds.stream().filter(k -> ItemStack.isSameItemSameTags(k.item, stack)).findFirst().orElse(null);
            if (kind == null) {
                kind = new Kind(LongStacks.copyWithTotal(stack, 1));
                kinds.add(kind);
            }
            kind.total = kind.total.add(BigInteger.valueOf(LongStacks.total(stack)));
            kind.stacks++;
        }
        return kinds;
    }

    private static boolean isLarge(List<Kind> kinds) {
        return kinds.stream().anyMatch(kind -> kind.total.compareTo(WINDOW) > 0);
    }

    /** @return as few stacks as possible with all of the items in them, or null if ints are enough to do that. */
    public static List<ItemStack> condense(Iterable<ItemStack> stacks) {
        List<Kind> kinds = kinds(stacks);
        if (!isLarge(kinds)) {
            return null;
        }
        List<ItemStack> condensed = new ArrayList<>();
        for (Kind kind : kinds) {
            BigInteger limit = BigInteger.valueOf(LongStacks.limit(kind.item));
            BigInteger left = kind.total;
            for (int i = 1; left.signum() > 0; i++) {
                // Never more stacks than there were, even if the limit was lowered since.
                BigInteger amount = i >= kind.stacks ? left.min(BigInteger.valueOf(Long.MAX_VALUE)) : left.min(limit);
                condensed.add(LongStacks.copyWithTotal(kind.item, amount.longValueExact()));
                left = left.subtract(amount);
            }
        }
        return condensed;
    }

    /**
     * Sorts the slots of a menu. Every slot gets what it may hold; if not all of the items find a place that way,
     * everything stays where it is.
     *
     * @return whether the caller must not sort any more
     */
    public static boolean sort(List<Slot> slots, Comparator<ItemStack> order) {
        List<Kind> kinds = kinds(slots.stream().map(Slot::getItem)::iterator);
        return isLarge(kinds) && sortKinds(kinds, slots, order);
    }

    /** The same for amounts of any size. */
    static void sortAll(List<Slot> slots, Comparator<ItemStack> order) {
        sortKinds(kinds(slots.stream().map(Slot::getItem)::iterator), slots, order);
    }

    private static boolean sortKinds(List<Kind> kinds, List<Slot> slots, Comparator<ItemStack> order) {
        kinds.sort((a, b) -> order.compare(a.item, b.item));
        ItemStack[] sorted = new ItemStack[slots.size()];
        for (Kind kind : kinds) {
            BigInteger left = kind.total;
            for (int i = 0; i < sorted.length && left.signum() > 0; i++) {
                Slot slot = slots.get(i);
                long limit = sorted[i] == null && slot.mayPlace(kind.item) ? LongStorage.limit(slot, kind.item) : 0;
                if (limit > 0) {
                    long amount = left.min(BigInteger.valueOf(limit)).longValueExact();
                    sorted[i] = LongStacks.copyWithTotal(kind.item, amount);
                    left = left.subtract(BigInteger.valueOf(amount));
                }
            }
            if (left.signum() > 0) {
                return true;
            }
        }
        for (Slot slot : slots) {
            ItemStack old = slot.getItem();
            if (LongStacks.hasOverflow(old) && !LongStacks.isView(old)) {
                // It is in the sorted stacks, so nothing has to give it back to the player.
                LongStacks.setTotal(old, old.getCount());
            }
            slot.set(ItemStack.EMPTY);
        }
        for (int i = 0; i < sorted.length; i++) {
            if (sorted[i] != null) {
                slots.get(i).set(sorted[i]);
            }
        }
        return true;
    }

    /** Whether the items of one kind in this storage are more than an int can count. */
    public static boolean isTooMuchForAnInt(IItemHandler handler) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (LongStacks.hasOverflow(stack)) {
                return true;
            }
            stacks.add(stack);
        }
        return kinds(stacks).stream().anyMatch(kind -> kind.total.bitLength() > 31);
    }
}
