/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import mekanism.api.inventory.IInventorySlot;
import mekanism.api.inventory.IMekanismInventory;
import mekanism.api.inventory.ISidedItemHandler;
import mekanism.common.capabilities.holder.IHolder;
import mekanism.common.capabilities.proxy.ProxyHandler;
import mekanism.common.capabilities.proxy.ProxyItemHandler;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import portb.biggerstacks.longstack.compat.MekanismHandlerAccess;

@Mixin(value = ProxyItemHandler.class, remap = false)
public abstract class ProxyItemHandlerMixin extends ProxyHandler implements MekanismHandlerAccess {
    @Shadow
    @Final
    private ISidedItemHandler inventory;

    private ProxyItemHandlerMixin(Direction side, IHolder holder) {
        super(side, holder);
    }

    @Override
    public IInventorySlot biggerstacks$getSlot(int slot) {
        return inventory instanceof IMekanismInventory machine ? machine.getInventorySlot(slot, side) : null;
    }
}
