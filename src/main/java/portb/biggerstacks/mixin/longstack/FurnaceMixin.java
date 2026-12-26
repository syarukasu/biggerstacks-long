/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceMixin {
    /** Goes on smelting when the window of the output is full. */
    @Inject(method = "canBurn", at = @At("RETURN"), cancellable = true)
    private void burnBeyondWindow(RegistryAccess registries, Recipe<?> recipe, NonNullList<ItemStack> items, int slotLimit, CallbackInfoReturnable<Boolean> cir) {
        ItemStack output = items.get(2);
        if (cir.getReturnValueZ() || recipe == null || items.get(0).isEmpty() || output.getCount() <= LongStacks.WINDOW - 64
                || slotLimit < LongStacks.WINDOW || !LongStorage.isLong((Container) (Object) this)) {
            return;
        }
        @SuppressWarnings("unchecked")
        ItemStack result = ((Recipe<Container>) recipe).assemble((Container) (Object) this, registries);
        if (!result.isEmpty() && ItemStack.isSameItem(output, result)
                && LongStacks.limit(output) - LongStacks.total(output) >= result.getCount()) {
            cir.setReturnValue(true);
        }
    }
}
