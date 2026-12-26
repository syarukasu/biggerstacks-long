/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.modularrouters;

import me.desht.modularrouters.util.InventoryUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(value = InventoryUtils.class, remap = false)
public class InventoryUtilsMixin {
    // A broken router drops its buffer in portions of 10 to 30 items: millions of entities for a big stack.
    @Inject(method = "dropInventoryItems", at = @At("HEAD"), require = 0)
    private static void dropBigStacksWhole(Level world, BlockPos pos, IItemHandler itemHandler, CallbackInfo ci) {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.getCount() > 64) {
                Containers.dropItemStack(world, pos.getX(), pos.getY(), pos.getZ(), LongStacks.split(stack, Long.MAX_VALUE));
            }
        }
    }
}
