/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.util;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.config.StackSizeRules;
import portb.biggerstacks.longstack.LongStacks;

public class SlotLimitHelper {
   public static void scaleSlotLimit(CallbackInfoReturnable<Integer> callbackInfoReturnable) {
      callbackInfoReturnable.cancel();
      callbackInfoReturnable.setReturnValue(scaleSlotLimit((Integer)callbackInfoReturnable.getReturnValue()));
   }

   public static int scaleSlotLimit(int original) {
      int newStackSize = StackSizeRules.getMaxStackSize();
      if (original == 1) {
         return 1;
      } else {
         return newStackSize < 64 ? 64 : Math.max(original, scale(original));
      }
   }

   public static void scaleTransferRate(CallbackInfoReturnable<Integer> callbackInfoReturnable, boolean respectSingle) {
      callbackInfoReturnable.cancel();
      callbackInfoReturnable.setReturnValue(scaleTransferRate((Integer)callbackInfoReturnable.getReturnValue(), respectSingle));
   }

   public static int scaleTransferRate(int originalRate, boolean respectSingle) {
      return originalRate == 1 && respectSingle ? 1 : Math.max(1, scale(originalRate));
   }

   // The product of two ints of this size does not fit an int.
   private static int scale(int original) {
      return (int)Math.min((long)original * StackSizeRules.getMaxStackSize() / 64, LongStacks.WINDOW);
   }

   public static int increaseTransferRate(int originalRate) {
      return originalRate == 1 ? 1 : Math.max(1, StackSizeRules.getMaxStackSize());
   }

   public static int getNewStackSize() {
      return Math.max(StackSizeRules.getMaxStackSize(), 64);
   }
}
