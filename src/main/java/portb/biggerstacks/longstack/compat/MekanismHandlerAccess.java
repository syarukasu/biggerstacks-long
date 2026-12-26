/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import mekanism.api.inventory.IInventorySlot;
import org.jetbrains.annotations.Nullable;

/** Implemented by Mekanism's ProxyItemHandler, the side of a machine that pipes see. */
public interface MekanismHandlerAccess {
    @Nullable
    IInventorySlot biggerstacks$getSlot(int slot);
}
