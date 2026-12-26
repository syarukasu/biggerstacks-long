/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

/** Every vanilla container and ItemStackHandler keeps its stacks in one of these. */
@Mixin(NonNullList.class)
public abstract class NonNullListMixin {
    @Shadow
    @Final
    private List<Object> list;

    @Inject(method = "set", at = @At("HEAD"))
    private void keepOverflow(int index, Object value, CallbackInfoReturnable<Object> cir) {
        if (value instanceof ItemStack stack && list.get(index) instanceof ItemStack old) {
            LongStacks.placed(old, stack, this);
        }
    }
}
