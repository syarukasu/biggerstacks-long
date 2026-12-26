/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.me.storage.ExternalStorageFacade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ExternalStorageFacade.class, remap = false)
public interface ExternalStorageFacadeAccessor {
    @Accessor("changeListener")
    Runnable biggerstacks$getChangeListener();
}
