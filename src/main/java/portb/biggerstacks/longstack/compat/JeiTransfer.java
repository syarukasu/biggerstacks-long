/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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

    /** So many of an item for one slot of the grid, and where JEI saw them. */
    private record Need(Slot target, Slot seen, ItemStack item, int count) {
    }

    private static final class Kind {
        final ItemStack item;
        final Map<Slot, Integer> targets = new LinkedHashMap<>();
        final Set<Slot> sources = new LinkedHashSet<>();
        long sets;

        Kind(ItemStack item) {
            this.item = item;
        }

        long perSet() {
            return targets.values().stream().mapToLong(Integer::longValue).sum();
        }
    }

    private JeiTransfer() {
    }

    /** Older versions of JEI: for each slot of the grid the slot where it saw the item, and one of it. */
    public static Map<Slot, ItemStack> take(Player player, Map<Slot, ?> required, List<Slot> grid, List<Slot> inventory, boolean completeSets) {
        List<Need> needs = new ArrayList<>();
        required.forEach((target, record) -> needs.add(new Need(target, component(record, "hint", Slot.class), component(record, "stack", ItemStack.class), 1)));
        return take(needs, player, grid, inventory, completeSets);
    }

    /** Newer versions: a list of records, with the slot of the grid and the count for each craft in them. */
    public static Map<Slot, ItemStack> take(Player player, List<?> required, List<Slot> grid, List<Slot> inventory, boolean completeSets) {
        List<Need> needs = new ArrayList<>();
        for (Object record : required) {
            ItemStack stack = component(record, "stack", ItemStack.class);
            needs.add(new Need(component(record, "recipeSlot", Slot.class), component(record, "hint", Slot.class), stack, stack == null ? 0 : stack.getCount()));
        }
        return take(needs, player, grid, inventory, completeSets);
    }

    /** @return what was taken for each slot of the grid, or null if JEI should do it */
    private static Map<Slot, ItemStack> take(List<Need> needs, Player player, List<Slot> grid, List<Slot> inventory, boolean completeSets) {
        List<Kind> kinds = new ArrayList<>();
        for (Need need : needs) {
            if (need.item == null || need.seen == null || need.target == null || need.count <= 0) {
                return null;
            }
            Kind kind = kinds.stream().filter(k -> ItemStack.isSameItemSameTags(k.item, need.item)).findFirst().orElse(null);
            if (kind == null) {
                kind = new Kind(need.item);
                kinds.add(kind);
                kind.sources.addAll(grid);
            }
            kind.targets.merge(need.target, need.count, Integer::sum);
            kind.sources.add(need.seen);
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
            kind.sets = total / kind.perSet();
            kind.targets.forEach((target, count) -> kind.sets = Math.min(kind.sets, target.getMaxStackSize(kind.item) / count));
            most = Math.max(most, kind.sets);
            least = Math.min(least, kind.sets);
        }
        if (least <= 0 || (completeSets ? least : most) <= FEW) {
            return null;
        }
        Map<Slot, ItemStack> taken = new HashMap<>();
        for (Kind kind : kinds) {
            long sets = completeSets ? least : kind.sets;
            long left = sets * kind.perSet();
            for (Slot slot : kind.sources) {
                long amount = Math.min(left, LongStacks.total(slot.getItem()));
                if (amount > 0) {
                    slot.onTake(player, LongStacks.take(slot, amount));
                    left -= amount;
                }
            }
            kind.targets.forEach((target, count) -> taken.put(target, kind.item.copyWithCount((int) (sets * count))));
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

    private static <T> T component(Object record, String name, Class<T> type) {
        try {
            Method method = record.getClass().getDeclaredMethod(name);
            method.setAccessible(true);
            return type.cast(method.invoke(record));
        } catch (ReflectiveOperationException | ClassCastException unknown) {
            return null;
        }
    }
}
