/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.longstack.LongStacks;

/** JEI's "move as many as possible", which moves the items one by one. */
public final class JeiTransfer {
    /** Up to so many sets JEI may do on its own. */
    private static final int FEW = 1024;

    private static final class Kind {
        final ItemStack item;
        final List<Slot> targets = new ArrayList<>();
        final Set<Slot> sources = new LinkedHashSet<>();
        long each;

        Kind(ItemStack item) {
            this.item = item;
        }
    }

    private JeiTransfer() {
    }

    /**
     * @param required JEI's own record for each slot of the grid: the slot where it saw the item, and one of it
     * @return what was taken for each slot of the grid, or null if JEI should do it
     */
    public static Map<Slot, ItemStack> take(Player player, Map<Slot, ?> required, List<Slot> grid, List<Slot> inventory, boolean completeSets) {
        List<Kind> kinds = new ArrayList<>();
        for (Map.Entry<Slot, ?> entry : required.entrySet()) {
            ItemStack item = component(entry.getValue(), ItemStack.class);
            Slot seen = component(entry.getValue(), Slot.class);
            if (item == null || seen == null) {
                return null;
            }
            Kind kind = kinds.stream().filter(k -> ItemStack.isSameItemSameTags(k.item, item)).findFirst().orElse(null);
            if (kind == null) {
                kind = new Kind(item);
                kinds.add(kind);
                kind.sources.addAll(grid);
            }
            kind.targets.add(entry.getKey());
            kind.sources.add(seen);
        }
        long most = 0;
        long least = Long.MAX_VALUE;
        for (Kind kind : kinds) {
            kind.sources.addAll(inventory);
            kind.sources.removeIf(slot -> !ItemStack.isSameItemSameTags(kind.item, slot.getItem()) || !slot.allowModification(player));
            long total = 0;
            for (Slot slot : kind.sources) {
                long count = LongStacks.total(slot.getItem());
                total = count > Long.MAX_VALUE - total ? Long.MAX_VALUE : total + count;
            }
            kind.each = total / kind.targets.size();
            for (Slot target : kind.targets) {
                kind.each = Math.min(kind.each, target.getMaxStackSize(kind.item));
            }
            most = Math.max(most, kind.each);
            least = Math.min(least, kind.each);
        }
        if (least <= 0 || (completeSets ? least : most) <= FEW) {
            return null;
        }
        Map<Slot, ItemStack> taken = new HashMap<>();
        for (Kind kind : kinds) {
            long each = completeSets ? least : kind.each;
            long left = each * kind.targets.size();
            for (Slot slot : kind.sources) {
                long amount = Math.min(left, LongStacks.total(slot.getItem()));
                if (amount > 0) {
                    slot.onTake(player, LongStacks.take(slot, amount));
                    left -= amount;
                }
            }
            for (Slot target : kind.targets) {
                taken.put(target, kind.item.copyWithCount((int) each));
            }
        }
        return taken;
    }

    /** JEI empties the grid by what getCount() shows: the player gets the rest first. */
    public static void giveOverflow(List<Slot> grid, Player player) {
        for (Slot slot : grid) {
            ItemStack stack = slot.getItem();
            if (LongStacks.hasOverflow(stack) && slot.mayPickup(player)) {
                ItemStack rest = LongStacks.split(stack, LongStacks.overflow(stack));
                player.getInventory().add(rest);
                if (!rest.isEmpty()) {
                    player.drop(rest, false);
                }
            }
        }
    }

    private static <T> T component(Object value, Class<T> type) {
        if (value != null && value.getClass().isRecord()) {
            for (RecordComponent component : value.getClass().getRecordComponents()) {
                if (component.getType() == type) {
                    try {
                        component.getAccessor().setAccessible(true);
                        return type.cast(component.getAccessor().invoke(value));
                    } catch (ReflectiveOperationException unknown) {
                        return null;
                    }
                }
            }
        }
        return null;
    }
}
