/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.util;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.config.StackSizeRules;
import portb.configlib.ItemProperties;
import portb.configlib.TagAccessor;

public class ItemStackSizeHelper {
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final Map<Item, Integer> itemStackSizeCache = new HashMap<>();

   public static void applyStackSizeToItem(Item item, CallbackInfoReturnable<Integer> returnInfo) {
      if (itemStackSizeCache.containsKey(item)) {
         Integer cached = itemStackSizeCache.get(item);
         if (cached != null) {
            returnInfo.cancel();
            returnInfo.setReturnValue(cached);
         }
      } else {
         applyStackSizeToItem(item.getDefaultInstance(), item, returnInfo);
      }
   }

   public static void applyStackSizeToItem(ItemStack itemstack, CallbackInfoReturnable<Integer> returnInfo) {
      applyStackSizeToItem(itemstack, null, returnInfo);
   }

   public static void applyStackSizeToItem(ItemStack itemstack, Item item, CallbackInfoReturnable<Integer> returnInfo) {
      if (StackSizeRules.getRuleSet() != null) {
         if (item == null) {
            item = itemstack.getItem();
         }

         if (itemStackSizeCache.containsKey(item)) {
            Integer cached = itemStackSizeCache.get(item);
            if (cached != null) {
               returnInfo.cancel();
               returnInfo.setReturnValue(cached);
            }

            return;
         }

         ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(item);
         Item itemFinal = item;
         StackSizeRules.getRuleSet()
            .determineStackSizeForItem(
               new ItemProperties(
                  itemKey.getNamespace(),
                  itemKey.toString(),
                  (Integer)returnInfo.getReturnValue(),
                  item.isEdible(),
                  item instanceof BlockItem,
                  item.canBeDepleted(),
                  item instanceof BucketItem,
                  new ItemStackSizeHelper.TagAccessorImpl(itemstack),
                  item.getClass()
               )
            )
            .ifPresentOrElse(stackSize -> {
               returnInfo.cancel();
               returnInfo.setReturnValue(stackSize);
               itemStackSizeCache.put(itemFinal, stackSize);
            }, () -> itemStackSizeCache.put(itemFinal, null));
      } else {
         LOGGER.debug("Stack size ruleset is somehow null, using fallback logic. Called from {}", CallingClassUtil.getCallerClassName());
         if ((Integer)returnInfo.getReturnValue() > 1) {
            returnInfo.cancel();
            returnInfo.setReturnValue(SlotLimitHelper.getNewStackSize());
         }
      }
   }

   public static void resetCache() {
      itemStackSizeCache.clear();
   }

   private static record TagAccessorImpl(ItemStack item) implements TagAccessor {
      @Override
      public boolean doesItemHaveTag(String tag) {
         return this.item.is(new TagKey<>(Registries.ITEM, new ResourceLocation(tag)));
      }
   }
}
