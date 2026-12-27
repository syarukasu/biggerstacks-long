/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.SortGuard;

/** Every packet of a mod comes through here, still on the network's thread. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CustomPayloadMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    private void beginPacket(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
        SortGuard.beginPacket(player, packet.getIdentifier().toString());
    }

    @Inject(method = "handleCustomPayload", at = @At("RETURN"))
    private void endPacket(ServerboundCustomPayloadPacket packet, CallbackInfo ci) {
        SortGuard.endPacket();
    }
}
