/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.util.Set;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.FactoryInputInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/** Mekanism's input, output and plain storage slots. */
public final class MekanismSlots {
    // Exact classes: bins, upgrades, energy and others treat their content in their own ways.
    private static final Set<Class<?>> LONG_SLOTS = Set.of(
            BasicInventorySlot.class, InputInventorySlot.class, OutputInventorySlot.class, FactoryInputInventorySlot.class);

    private MekanismSlots() {
    }

    public static void register() {
        LongStorage.addSlotRule((slot, stack) -> slot instanceof InventoryContainerSlot containerSlot
                && containerSlot.getInventorySlot() instanceof BasicInventorySlot basicSlot ? limit(basicSlot, stack) : -1);
    }

    public static long limit(BasicInventorySlot slot, ItemStack stack) {
        int visible = slot.getLimit(stack);
        return visible >= LongStacks.WINDOW && LONG_SLOTS.contains(slot.getClass()) ? Math.max(visible, LongStacks.limit(stack)) : visible;
    }

    /** How many items fit into a slot of a menu, if the stack may go there at all. */
    public static long room(Slot slot, ItemStack stack) {
        ItemStack inSlot = slot.getItem();
        if (!slot.mayPlace(stack) || !inSlot.isEmpty() && !ItemStack.isSameItemSameTags(inSlot, stack)) {
            return 0;
        }
        return LongStorage.limit(slot, stack) - LongStacks.total(inSlot);
    }
}
