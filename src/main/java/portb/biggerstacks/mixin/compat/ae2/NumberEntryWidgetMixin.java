/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.client.gui.widgets.NumberEntryWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = NumberEntryWidget.class, remap = false)
public abstract class NumberEntryWidgetMixin {
    /** The number of characters; the largest long has 19. */
    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 16), require = 0)
    private int allowLongNumbers(int length) {
        return 32;
    }
}
