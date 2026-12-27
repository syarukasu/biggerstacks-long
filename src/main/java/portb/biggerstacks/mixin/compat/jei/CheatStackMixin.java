/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.jei;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

/** A full stack from JEI's list in cheat mode: middle click, shift click or a number key. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.util.CommandUtil", remap = false)
public abstract class CheatStackMixin {
    @Inject(method = "copyWithSize(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void fullStack(ItemStack stack, int size, CallbackInfoReturnable<ItemStack> cir) {
        if (size >= LongStacks.WINDOW && LongStacks.limit(stack) > LongStacks.WINDOW) {
            cir.setReturnValue(LongStacks.full(stack, size));
        }
    }
}
