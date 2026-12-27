/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.astral_mekanism;

import java.util.List;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.AddonFactories;

/** Astral Mekanism's factories, with up to 256 processes, are not based on Mekanism's and sort in their own way. */
@Pseudo
@Mixin(targets = "astral_mekanism.block.blockentity.normalfactory.BEEnergizedSmeltingFactory", remap = false)
public abstract class ProgressFactoryMixin {
    @Inject(method = "sort", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void sortLongStacks(CallbackInfo ci) {
        List<InputInventorySlot> inputs = ((TileEntityMekanism) (Object) this).getInventorySlots(null).stream()
                .filter(InputInventorySlot.class::isInstance).map(InputInventorySlot.class::cast).toList();
        if (AddonFactories.sort(inputs)) {
            ci.cancel();
        }
    }
}
