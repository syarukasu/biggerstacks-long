/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.IndexedMessageCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.SortGuard;

@Mixin(value = IndexedMessageCodec.class, remap = false)
public abstract class MessageCodecMixin {
    @Inject(method = "tryDecode", at = @At("HEAD"))
    private static void noteType(FriendlyByteBuf payload, Supplier<NetworkEvent.Context> context, int index, @Coerce Object codec, CallbackInfo ci) {
        SortGuard.messageType(((MessageTypeAccessor) codec).biggerstacks$getMessageType());
    }
}
