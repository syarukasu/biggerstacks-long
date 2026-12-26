/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.config.ServerConfig;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(ItemEntity.class)
public abstract class ItemEntityLongMixin {
    @Shadow
    public abstract ItemStack getItem();

    @Inject(method = "setItem", at = @At("HEAD"))
    private void keepOverflow(ItemStack stack, CallbackInfo ci) {
        LongStacks.placed(getItem(), stack, this);
    }

    // Dropped stacks merge past the window only if the config says so. The int sums compared here stay below
    // Integer.MAX_VALUE, as two windows add up to less than that.
    @Redirect(method = "isMergable", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int allowLongMerge(ItemStack stack) {
        return biggerstacks$maxCountToMerge(stack);
    }

    @Redirect(method = "areMergable", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private static int allowLongMergeInto(ItemStack stack) {
        return biggerstacks$maxCountToMerge(stack);
    }

    @Unique
    private static int biggerstacks$maxCountToMerge(ItemStack stack) {
        int visible = stack.getMaxStackSize();
        if (visible >= LongStacks.WINDOW && ServerConfig.get().mergeLongDrops.get()
                && LongStacks.total(stack) < LongStacks.limit(stack)) {
            return Integer.MAX_VALUE;
        }
        return visible;
    }

    @Inject(method = "merge(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true)
    private static void mergeLong(ItemStack into, ItemStack from, int max, CallbackInfoReturnable<ItemStack> cir) {
        if ((long) into.getCount() + from.getCount() <= LongStacks.WINDOW) {
            return;
        }
        long moved = Math.min(LongStacks.total(from), LongStacks.limit(into) - LongStacks.total(into));
        if (moved > 0) {
            LongStacks.shrink(from, moved);
            LongStacks.grow(into, moved);
        }
        cir.setReturnValue(into);
    }
}
