/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import net.minecraft.world.Container;

/** Implemented by Forge's SidedInvWrapper. */
public interface SidedInvWrapperAccess {
    Container biggerstacks$getInv();
}
