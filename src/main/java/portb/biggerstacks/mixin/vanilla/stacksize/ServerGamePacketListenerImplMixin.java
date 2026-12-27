/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.vanilla.stacksize;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.util.SlotLimitHelper;

@Mixin({ServerGamePacketListenerImpl.class})
public class ServerGamePacketListenerImplMixin {
   @ModifyConstant(
      method = {"handleSetCreativeModeSlot"},
      constant = {@Constant(
         intValue = 64
      )}
   )
   private int increaseStackLimit(int value) {
      return SlotLimitHelper.getNewStackSize();
   }

   /** The client of a creative player says how many it wants. */
   @ModifyVariable(method = {"handleSetCreativeModeSlot"}, at = @At("STORE"), ordinal = 0)
   private ItemStack limitLongStack(ItemStack stack) {
      long limit = Math.max(LongStacks.WINDOW, LongStacks.limit(stack));
      if (LongStacks.total(stack) > limit) {
         LongStacks.setTotal(stack, limit);
      }
      return stack;
   }
}
