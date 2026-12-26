/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import appeng.api.stacks.AEItemKey;
import appeng.helpers.externalstorage.GenericStackInv;
import appeng.menu.slot.AppEngSlot;
import appeng.util.ConfigMenuInventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.longstack.LongStorage;

/** The storage slots of AE2's interfaces and pattern providers, which count in longs themselves. */
public final class Ae2Slots {
    private Ae2Slots() {
    }

    public static void register() {
        LongStorage.addSlotRule(Ae2Slots::limit);
    }

    public static boolean isStorage(Slot slot) {
        return slot instanceof AppEngSlot appEngSlot
                && appEngSlot.getInventory() instanceof ConfigMenuInventory inventory
                && inventory.getDelegate().getMode() == GenericStackInv.Mode.STORAGE;
    }

    private static long limit(Slot slot, ItemStack stack) {
        AEItemKey key = isStorage(slot) ? AEItemKey.of(stack) : null;
        return key == null ? -1 : ((ConfigMenuInventory) ((AppEngSlot) slot).getInventory()).getDelegate().getMaxAmount(key);
    }
}
