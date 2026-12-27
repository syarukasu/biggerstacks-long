/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.jei;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;

/** The server's side of it, and the client's in the creative inventory: more of what the cursor holds already. */
@Pseudo
@Mixin(targets = "mezz.jei.common.util.ServerCommandUtil", remap = false)
public abstract class CheatPickupMixin {
    @Inject(method = "mousePickupItemStack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void addToLongStack(Player player, ItemStack stack, CallbackInfo ci) {
        long limit = Math.max(LongStacks.WINDOW, LongStacks.limit(stack));
        if (LongStacks.total(stack) > limit) {
            LongStacks.setTotal(stack, limit);
        }
        ItemStack cursor = player.containerMenu.getCarried();
        if (cursor.isEmpty() || !ItemStack.isSameItemSameTags(cursor, stack) || LongStacks.total(stack) <= LongStacks.WINDOW - cursor.getCount()) {
            return;
        }
        LongStacks.grow(cursor, Math.max(0, Math.min(LongStacks.total(stack), limit - LongStacks.total(cursor))));
        if (player instanceof ServerPlayer) {
            player.containerMenu.broadcastChanges();
        }
        ci.cancel();
    }
}
