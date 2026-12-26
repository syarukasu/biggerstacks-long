/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

/** AE2's menu for the amount an interface keeps in stock, in longs. */
public interface LongStockMenu {
    /** The amount set so far, or -1 before the server sent it. */
    long biggerstacks$getInitialAmount();

    long biggerstacks$getMaxAmount();

    void biggerstacks$confirm(long amount);
}
