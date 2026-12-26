/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.sophisticatedcore;

import net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.stack.StackUpgradeItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({InventoryHandler.class})
public class BaseSlotLimitFixMixin {
   @Shadow
   @Final
   protected IStorageWrapper storageWrapper;

   @Redirect(
      method = {"*"},
      at = @At(
         value = "FIELD",
         target = "Lnet/p3pp3rf1y/sophisticatedcore/inventory/InventoryHandler;baseSlotLimit:I",
         opcode = 180
      )
   )
   private int biggerstacks_computeBaseStackLimit(InventoryHandler inventoryHandler) {
      return StackUpgradeItem.getInventorySlotLimit(this.storageWrapper);
   }
}
