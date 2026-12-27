/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

/** Appends the overflow to every stack that is sent; one byte for ordinary stacks. */
@Mixin(FriendlyByteBuf.class)
public abstract class FriendlyByteBufLongMixin {
    @Inject(method = "writeItemStack", at = @At("RETURN"), remap = false)
    private void writeOverflow(ItemStack stack, boolean limitedTag, CallbackInfoReturnable<FriendlyByteBuf> cir) {
        if (!stack.isEmpty()) {
            ((FriendlyByteBuf) (Object) this).writeVarLong(LongStacks.overflow(stack));
        }
    }

    // The second return: the first one is for an empty stack, which has no overflow in the stream.
    @Inject(method = "readItem", at = @At(value = "RETURN", ordinal = 1))
    private void readOverflow(CallbackInfoReturnable<ItemStack> cir) {
        long overflow = ((FriendlyByteBuf) (Object) this).readVarLong();
        ItemStack stack = cir.getReturnValue();
        if (overflow > 0 && stack.getCount() == LongStacks.WINDOW) {
            // Not limited here: a client has to know what is really in a slot, even if the limit was lowered since.
            LongStacks.grow(stack, overflow);
        }
    }
}
