/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.helpers.InventoryAction;
import appeng.menu.slot.CraftingTermSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.BulkCraft;

@Mixin(value = CraftingTermSlot.class, remap = false)
public abstract class CraftingTermSlotMixin {
    /** A shift click crafts a stack one by one, with a look through the network each time: a billion would take days. */
    @Redirect(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I", remap = true))
    private int craftsPerClick(ItemStack result, InventoryAction action, Player player) {
        // AE2 crafts 36 stacks for the last of its actions.
        return Math.min(result.getMaxStackSize(), action == InventoryAction.CRAFT_ALL ? 64 : BulkCraft.ITEMS_IN_TERMINALS);
    }
}
