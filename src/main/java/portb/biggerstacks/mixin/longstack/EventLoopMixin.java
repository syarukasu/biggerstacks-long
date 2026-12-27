/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import portb.biggerstacks.longstack.compat.SortGuard;

/** What a packet's handler gives the server's thread to do. */
@Mixin(BlockableEventLoop.class)
public abstract class EventLoopMixin {
    @ModifyVariable(method = "execute", at = @At("HEAD"), argsOnly = true)
    private Runnable guard(Runnable task) {
        return SortGuard.wrap(this, task);
    }
}
