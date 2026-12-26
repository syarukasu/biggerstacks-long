/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.util;

import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.StackSizes;
import portb.configlib.ItemProperties;
import portb.configlib.TagAccessor;

public class ItemStackSizeHelper {
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final long NO_RULE = 0;
   // Used by the client and the integrated server at the same time.
   private static final Map<Item, Long> itemStackSizeCache = new ConcurrentHashMap<>();

   public static void applyStackSizeToItem(Item item, CallbackInfoReturnable<Integer> returnInfo) {
      Long cached = itemStackSizeCache.get(item);
      if (cached != null) {
         returnVisible(cached, returnInfo);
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

         Long cached = itemStackSizeCache.get(item);
         if (cached != null) {
            returnVisible(cached, returnInfo);
            return;
         }

         ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(item);
         long stackSize = StackSizeRules.getRuleSet()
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
            .map(StackSizes::decode)
            .orElse(NO_RULE);
         itemStackSizeCache.put(item, stackSize);
         returnVisible(stackSize, returnInfo);
      } else {
         LOGGER.debug("Stack size ruleset is somehow null, using fallback logic. Called from {}", CallingClassUtil.getCallerClassName());
         if ((Integer)returnInfo.getReturnValue() > 1) {
            returnInfo.cancel();
            returnInfo.setReturnValue(SlotLimitHelper.getNewStackSize());
         }
      }
   }

   private static void returnVisible(long stackSize, CallbackInfoReturnable<Integer> returnInfo) {
      if (stackSize != NO_RULE) {
         returnInfo.setReturnValue((int)Math.min(stackSize, LongStacks.WINDOW));
      }
   }

   /** The real largest stack size, of which {@code getMaxStackSize()} shows at most {@link LongStacks#WINDOW}. */
   public static long getLongStackSize(ItemStack itemstack) {
      int visible = itemstack.getMaxStackSize();
      if (visible < LongStacks.WINDOW) {
         return visible;
      }

      Long cached = itemStackSizeCache.get(itemstack.getItem());
      return cached == null ? visible : Math.max(visible, cached);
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
