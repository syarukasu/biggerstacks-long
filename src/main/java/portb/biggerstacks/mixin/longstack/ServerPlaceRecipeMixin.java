/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(ServerPlaceRecipe.class)
public abstract class ServerPlaceRecipeMixin {
    /** The recipe book gives a copy of the grid back to the player and then clears the grid. */
    @Redirect(method = "clearGrid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack giveAllBack(ItemStack stack) {
        ItemStack all = LongStacks.snapshot(stack);
        if (LongStacks.hasOverflow(stack)) {
            LongStacks.setTotal(stack, stack.getCount());
        }
        return all;
    }
}
