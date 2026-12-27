/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStackAccess;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.StackData;

@Mixin(ItemStack.class)
public abstract class ItemStackLongMixin implements LongStackAccess {
    /** The full amount; written beside upstream's Count and BigCount, which then hold the window. */
    @Unique
    private static final String LONG_COUNT = "BsLongCount";

    @Shadow
    private int count;

    @Unique
    private StackData biggerstacks$data;

    @Override
    public StackData biggerstacks$getData() {
        return biggerstacks$data;
    }

    @Override
    public void biggerstacks$setData(StackData data) {
        biggerstacks$data = data;
    }

    @Override
    public int biggerstacks$getRawCount() {
        return count;
    }

    @Override
    public void biggerstacks$setRawCount(int count) {
        this.count = count;
    }

    // The change counts, not the value: code that sets getCount() - 1 must not lose what it could not see.
    @Inject(method = "setCount", at = @At("TAIL"))
    private void refillWindow(int newCount, CallbackInfo ci) {
        StackData data = biggerstacks$data;
        if (data == null || data.overflow <= 0) {
            return;
        }
        long total = count > Long.MAX_VALUE - data.overflow ? Long.MAX_VALUE : count + data.overflow;
        long visible = Math.min(total, LongStacks.WINDOW);
        count = (int) visible;
        data.overflow = Math.max(0, total - visible);
    }

    @Inject(method = "copy", at = @At("RETURN"))
    private void rememberOrigin(CallbackInfoReturnable<ItemStack> cir) {
        StackData data = biggerstacks$data;
        if (data == null || cir.getReturnValue() == ItemStack.EMPTY) {
            return;
        }
        ItemStack origin = data.overflow > 0 ? (ItemStack) (Object) this : data.origin();
        if (origin == null) {
            return;
        }
        StackData copy = new StackData();
        copy.setOrigin(origin);
        copy.originOverflow = data.overflow > 0 ? data.overflow : data.originOverflow;
        ((LongStackAccess) (Object) cir.getReturnValue()).biggerstacks$setData(copy);
    }

    @Inject(method = "matches(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private static void compareOverflow(ItemStack a, ItemStack b, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !LongStacks.sameOverflow(a, b)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void saveLongCount(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        StackData data = biggerstacks$data;
        if (data != null && data.overflow > 0) {
            tag.putLong(LONG_COUNT, count + data.overflow);
        } else {
            tag.remove(LONG_COUNT);
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("RETURN"))
    private void readLongCount(CompoundTag tag, CallbackInfo ci) {
        // A smaller count was written by something that does not know the long one, which is then out of date.
        if (tag.contains(LONG_COUNT, Tag.TAG_LONG) && count >= LongStacks.WINDOW) {
            LongStacks.setTotal((ItemStack) (Object) this, tag.getLong(LONG_COUNT));
        }
    }
}
