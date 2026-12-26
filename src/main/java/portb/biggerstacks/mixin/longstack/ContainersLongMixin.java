/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;

@Mixin(Containers.class)
public abstract class ContainersLongMixin {
    // Vanilla drops a stack in small portions until nothing is left, which would never end here.
    @Inject(method = "dropItemStack", at = @At("HEAD"), cancellable = true)
    private static void dropWhole(Level level, double x, double y, double z, ItemStack stack, CallbackInfo ci) {
        if (LongStacks.hasOverflow(stack)) {
            ItemEntity entity = new ItemEntity(level, Math.floor(x) + 0.5, Math.floor(y) + 0.25, Math.floor(z) + 0.5,
                    LongStacks.split(stack, Long.MAX_VALUE));
            level.addFreshEntity(entity);
            ci.cancel();
        }
    }
}
