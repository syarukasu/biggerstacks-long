/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.VanillaInventoryCodeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStorage;

/** Forge's side of the hopper. */
@Mixin(value = VanillaInventoryCodeHooks.class, remap = false)
public abstract class VanillaInventoryCodeHooksMixin {
    @Inject(method = "isFull", at = @At("RETURN"), cancellable = true)
    private static void lookBeyondWindow(IItemHandler handler, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !LongStorage.isLong(handler)) {
            return;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (LongStorage.hasRoomBeyondWindow(handler.getStackInSlot(slot), 1, handler.getSlotLimit(slot))) {
                cir.setReturnValue(false);
                return;
            }
        }
    }
}
