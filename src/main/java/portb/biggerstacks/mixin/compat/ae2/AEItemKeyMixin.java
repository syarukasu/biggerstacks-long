/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.stacks.AEItemKey;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(value = AEItemKey.class, remap = false)
public abstract class AEItemKeyMixin {
    @Shadow
    public abstract ItemStack toStack();

    // AE2 drops one stack after the other and gives up after a thousand.
    @Inject(method = "addDrops", at = @At("HEAD"), cancellable = true)
    private void dropWhole(long amount, List<ItemStack> drops, Level level, BlockPos pos, CallbackInfo ci) {
        if (amount > LongStacks.WINDOW) {
            ItemStack stack = toStack();
            LongStacks.setTotal(stack, amount);
            drops.add(stack);
            ci.cancel();
        }
    }
}
