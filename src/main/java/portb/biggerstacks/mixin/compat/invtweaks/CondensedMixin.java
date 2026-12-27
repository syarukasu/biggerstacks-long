/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.invtweaks;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.compat.SortingMods;

/** The sort of the player's own inventory puts these stacks into it after emptying it. */
@Pseudo
@Mixin(targets = "invtweaks.util.Utils", remap = false)
public abstract class CondensedMixin {
    @Inject(method = "condensed", at = @At("HEAD"), cancellable = true)
    private static void condenseLongStacks(Iterable<ItemStack> stacks, CallbackInfoReturnable<List<ItemStack>> cir) {
        List<ItemStack> condensed = SortingMods.condense(stacks);
        if (condensed != null) {
            cir.setReturnValue(condensed);
        }
    }
}
