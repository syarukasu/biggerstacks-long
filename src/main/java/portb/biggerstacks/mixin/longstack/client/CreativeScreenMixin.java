/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack.client;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import portb.biggerstacks.longstack.LongStacks;

/** A full stack from the creative inventory. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeScreenMixin {
    @Redirect(method = "slotClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copyWithCount(I)Lnet/minecraft/world/item/ItemStack;"),
            require = 0, expect = 0)
    private ItemStack fullStack(ItemStack stack, int count, Slot slot, int slotId, int button, ClickType type) {
        // What is thrown away stays a window: it lies on the ground.
        return type == ClickType.THROW ? stack.copyWithCount(count) : LongStacks.full(stack, count);
    }

    @Redirect(method = "slotClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V"), require = 0, expect = 0)
    private void fillUp(ItemStack stack, int count) {
        LongStacks.setTotal(stack, count >= LongStacks.WINDOW ? Math.max(count, LongStacks.limit(stack)) : count);
    }
}
