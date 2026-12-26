/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import portb.biggerstacks.longstack.BulkCraft;

@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin implements BulkCraft.Grid {
    @Shadow
    @Final
    private CraftingContainer craftSlots;

    @Override
    public CraftingContainer biggerstacks$getGrid() {
        return craftSlots;
    }
}
