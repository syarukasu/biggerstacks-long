/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.me.storage.ExternalStorageFacade;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/**
 * What AE2 sees of a chest or machine: storage buses, pattern providers and others. AE2 counts in longs here and only
 * the item handler in between does not. The handler still decides about every slot, by a window that is moved through
 * it; if that passes whole, the rest follows directly.
 */
@Mixin(targets = "appeng.me.storage.ExternalStorageFacade$ItemHandlerFacade", remap = false)
public abstract class ItemHandlerFacadeMixin extends ExternalStorageFacade {
    @Shadow
    @Final
    private IItemHandler handler;

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= LongStacks.WINDOW || !(what instanceof AEItemKey item)) {
            return super.insert(what, amount, mode, source);
        }
        boolean simulate = mode.isSimulate();
        long done = 0;
        for (int slot = 0; slot < handler.getSlots() && done < amount; slot++) {
            int chunk = (int) Math.min(amount - done, LongStacks.WINDOW);
            ItemStack stack = item.toStack(chunk);
            ItemStack before = handler.getStackInSlot(slot);
            // Counted before anything moves, as the stack may be the slot's own.
            long room = LongStorage.limit(handler, slot, stack) - (item.matches(before) ? LongStacks.total(before) : 0);
            int accepted = chunk - handler.insertItem(slot, stack, simulate).getCount();
            done += accepted;
            long more = Math.min(amount - done, room - accepted);
            if (accepted == chunk && more > 0) {
                if (!simulate) {
                    ItemStack inSlot = handler.getStackInSlot(slot);
                    LongStacks.grow(inSlot, more);
                    biggerstacks$syncSlot(slot, inSlot);
                }
                done += more;
            }
        }
        return biggerstacks$changed(done, simulate);
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount <= LongStacks.WINDOW || !(what instanceof AEItemKey item)) {
            return super.extract(what, amount, mode, source);
        }
        boolean simulate = mode.isSimulate();
        long done = 0;
        for (int slot = 0; slot < handler.getSlots() && done < amount; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!item.matches(stack)) {
                continue;
            }
            int chunk = (int) Math.min(amount - done, LongStacks.WINDOW);
            long left = LongStorage.limit(handler, slot, stack) < 0 ? 0 : LongStacks.total(stack) - chunk;
            int taken = handler.extractItem(slot, chunk, simulate).getCount();
            done += taken;
            long more = Math.min(amount - done, left);
            if (taken == chunk && more > 0) {
                if (!simulate) {
                    ItemStack inSlot = handler.getStackInSlot(slot);
                    LongStacks.shrink(inSlot, more);
                    biggerstacks$syncSlot(slot, inSlot.isEmpty() ? ItemStack.EMPTY : inSlot);
                }
                done += more;
            }
        }
        return biggerstacks$changed(done, simulate);
    }

    @Unique
    private void biggerstacks$syncSlot(int slot, ItemStack stack) {
        if (handler instanceof IItemHandlerModifiable modifiable) {
            modifiable.setStackInSlot(slot, stack);
        }
    }

    @Unique
    private long biggerstacks$changed(long moved, boolean simulate) {
        Runnable listener = ((ExternalStorageFacadeAccessor) this).biggerstacks$getChangeListener();
        if (moved > 0 && !simulate && listener != null) {
            listener.run();
        }
        return moved;
    }

    @Inject(method = "getAvailableStacks", at = @At("RETURN"))
    private void reportOverflow(KeyCounter out, CallbackInfo ci) {
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (LongStacks.hasOverflow(stack) && (!extractableOnly || !handler.extractItem(slot, 1, true).isEmpty())) {
                out.add(AEItemKey.of(stack), LongStacks.overflow(stack));
            }
        }
    }
}
