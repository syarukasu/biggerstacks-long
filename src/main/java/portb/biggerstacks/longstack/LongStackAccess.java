/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import org.jetbrains.annotations.Nullable;

/** Implemented by ItemStack. Use {@link LongStacks} instead of calling this directly. */
public interface LongStackAccess {
    @Nullable
    StackData biggerstacks$getData();

    void biggerstacks$setData(@Nullable StackData data);

    int biggerstacks$getRawCount();

    void biggerstacks$setRawCount(int count);
}
