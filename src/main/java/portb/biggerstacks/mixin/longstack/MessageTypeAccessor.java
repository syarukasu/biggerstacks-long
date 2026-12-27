/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraftforge.network.simple.IndexedMessageCodec$MessageHandler", remap = false)
public interface MessageTypeAccessor {
    @Accessor(value = "messageType", remap = false)
    Class<?> biggerstacks$getMessageType();
}
