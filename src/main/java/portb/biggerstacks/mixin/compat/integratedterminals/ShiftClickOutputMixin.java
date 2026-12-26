/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.integratedterminals;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.BulkCraft;

/** A shift click in a crafting terminal crafts a stack one by one. */
@Pseudo
@Mixin(targets = "org.cyclops.integratedterminals.network.packet.TerminalStorageIngredientItemStackCraftingGridShiftClickOutput", remap = false)
public abstract class ShiftClickOutputMixin {
    @Redirect(method = "actionServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I", remap = true), require = 0, expect = 0)
    private int craftsPerClick(ItemStack result) {
        return Math.min(result.getMaxStackSize(), BulkCraft.ITEMS_IN_TERMINALS);
    }
}
