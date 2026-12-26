/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.function.Predicate;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(ContainerHelper.class)
public abstract class ContainerHelperMixin {
    /** {@code /clear} without an amount removes the whole stack. */
    @Inject(method = "clearOrCountMatchingItems(Lnet/minecraft/world/item/ItemStack;Ljava/util/function/Predicate;IZ)I", at = @At("HEAD"))
    private static void clearOverflow(ItemStack stack, Predicate<ItemStack> filter, int max, boolean simulate, CallbackInfoReturnable<Integer> cir) {
        if (max < 0 && !simulate && LongStacks.hasOverflow(stack) && filter.test(stack)) {
            LongStacks.setTotal(stack, LongStacks.WINDOW);
        }
    }
}
