/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.CraftingGrid;
import portb.biggerstacks.longstack.LostOverflow;

@Mixin(TransientCraftingContainer.class)
public abstract class CraftingContainerMixin implements CraftingGrid {
    @Shadow
    @Final
    private AbstractContainerMenu menu;
    @Shadow
    @Final
    private NonNullList<ItemStack> items;

    @Override
    public AbstractContainerMenu biggerstacks$getMenu() {
        return menu;
    }

    /** Int code that puts something else into the grid only took care of the window. */
    @Inject(method = "setItem", at = @At("HEAD"))
    private void rememberReplaced(int slot, ItemStack stack, CallbackInfo ci) {
        if (menu instanceof LostOverflow.Source source) {
            source.biggerstacks$remember(items.get(slot), stack, owner -> owner == items);
        }
    }
}
