/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.util.Set;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.proxy.ProxyItemHandler;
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

    // The same slots of add-ons, which made classes of their own for pages or for limits by tier.
    private static final Set<String> ADDON_SLOTS = Set.of(
            "astral_mekanism.block.blockentity.elements.slot.paged.PagedBasicInventorySlot",
            "astral_mekanism.block.blockentity.elements.slot.paged.PagedInputInventorySlot",
            "astral_mekanism.block.blockentity.elements.slot.paged.PagedOutputInventorySlot",
            "com.jerry.mekaf.common.inventory.slot.AdvancedFactoryInputInventorySlot",
            "com.jerry.mekmm.common.inventory.slot.MoreMachineFactoryInputInventorySlot",
            "com.jerry.mekanism_extras.common.inventory.slot.ExtraFactoryInputInventorySlot",
            "com.jerry.mekanism_extras.common.inventory.slot.ExtraFactoryOutputInventorySlot",
            "com.jerry.mekanism_extras.common.inventory.slot.StackableInputInventorySlot",
            "com.jerry.mekanism_extras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryInputInventorySlot",
            "com.jerry.mekanism_extras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryOutputInventorySlot",
            "com.jerry.mekanism_extras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryInputInventorySlot",
            "com.jerry.mekanism_extras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryOutputInventorySlot",
            "io.github.masyumero.emextras.common.inventory.slot.EMExtraFactoryInputInventorySlot",
            "io.github.masyumero.emextras.common.inventory.slot.EMExtraFactoryOutputInventorySlot",
            "io.github.masyumero.emextras.common.integration.mekaf.inventory.slot.EMExtraAdvancedFactoryInputInventorySlot",
            "io.github.masyumero.emextras.common.integration.mekaf.inventory.slot.EMExtraAdvancedFactoryOutputInventorySlot",
            "io.github.masyumero.emextras.common.integration.mekmm.inventory.slot.EMExtraMoreMachineFactoryInputInventorySlot",
            "io.github.masyumero.emextras.common.integration.mekmm.inventory.slot.EMExtraMoreMachineFactoryOutputInventorySlot");

    private static final ClassValue<Boolean> IS_LONG = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return LONG_SLOTS.contains(type) || ADDON_SLOTS.contains(type.getName());
        }
    };

    private MekanismSlots() {
    }

    public static void register() {
        LongStorage.addSlotRule((slot, stack) -> slot instanceof InventoryContainerSlot containerSlot
                && containerSlot.getInventorySlot() instanceof BasicInventorySlot basicSlot ? limit(basicSlot, stack) : -1);
        LongStorage.addHandlerRule((handler, index, stack) -> handler instanceof ProxyItemHandler proxy
                && ((MekanismHandlerAccess) proxy).biggerstacks$getSlot(index) instanceof BasicInventorySlot basicSlot ? limit(basicSlot, stack) : -1);
    }

    public static boolean isLong(IInventorySlot slot) {
        return IS_LONG.get(slot.getClass());
    }

    public static long limit(BasicInventorySlot slot, ItemStack stack) {
        int visible = slot.getLimit(stack);
        return visible >= LongStacks.WINDOW && isLong(slot) ? Math.max(visible, LongStacks.limit(stack)) : visible;
    }

    /** For machines that empty a slot after they used what getCount() shows: the rest stays. */
    public static void useVisible(BasicInventorySlot slot) {
        if (LongStacks.hasOverflow(slot.getStack())) {
            slot.getStack().setCount(0);
            slot.onContentsChanged();
        } else {
            slot.setEmpty();
        }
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
