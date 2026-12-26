/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import net.minecraft.world.item.ItemStack;

/** What a stack knows beyond its int count. Only stacks past the window, and copies of those, carry one. */
public final class StackData {
    /** Items beyond the int count; while this is above zero the count is exactly {@link LongStacks#WINDOW}. */
    public long overflow;
    /** For a copy: the stack it was copied from, and that stack's overflow at the time. */
    public ItemStack origin;
    public long originOverflow;
    /** The list, menu or entity that holds this stack; null once it was taken out and not put anywhere yet. */
    public Object owner;
    /**
     * Set on a stack that a slot made up to show what it holds. Changing such a stack changes nothing in the slot, so
     * items may only be taken from it through {@link LongStacks#take}.
     */
    public boolean view;
    /** Counts the times this stack was put somewhere. */
    public int placements;
}
