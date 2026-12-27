/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.sophisticatedcore;

import java.util.Comparator;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.SortingMods;

/** It adds up all stacks of an item in an int: three full ones are too many, and all of them would vanish. */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.util.InventorySorter", remap = false)
public abstract class InventorySorterMixin {
    @Inject(method = "sortHandler(Lnet/minecraftforge/items/IItemHandlerModifiable;Ljava/util/Comparator;Ljava/util/Set;Ljava/util/Set;Ljava/util/function/BiPredicate;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void leaveAsItIs(IItemHandlerModifiable handler, Comparator<?> order, Set<Integer> locked, Set<Integer> memorized,
                                    BiPredicate<Integer, ItemStack> matches, CallbackInfo ci) {
        if (SortingMods.isTooMuchForAnInt(handler)) {
            ci.cancel();
        }
    }

    // All there is in older versions.
    @Inject(method = "sortHandler(Lnet/minecraftforge/items/IItemHandlerModifiable;Ljava/util/Comparator;Ljava/util/Set;)V",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void leaveAsItIs(IItemHandlerModifiable handler, Comparator<?> order, Set<Integer> locked, CallbackInfo ci) {
        if (SortingMods.isTooMuchForAnInt(handler)) {
            ci.cancel();
        }
    }
}
