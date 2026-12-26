/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.inventories.InternalInventory;
import org.spongepowered.asm.mixin.Mixin;
import portb.biggerstacks.util.SlotLimitHelper;

@Mixin({InternalInventory.class})
public interface InternalInventoryMixin extends InternalInventory {
   default int getSlotLimit(int slot) {
      return SlotLimitHelper.getNewStackSize();
   }
}
