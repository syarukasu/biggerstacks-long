/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LostOverflow;

/** The copies a menu keeps to find out what to send, and its cursor. */
@Mixin(AbstractContainerMenu.class)
public abstract class MenuSyncMixin implements LostOverflow.Source {
    @Shadow
    private ItemStack carried;

    @Unique
    private List<LostOverflow.Replaced> biggerstacks$replaced;

    @Redirect(method = {"sendAllDataToRemote", "synchronizeCarriedToRemote", "setRemoteSlot", "setRemoteCarried"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack copyWithOverflow(ItemStack stack) {
        return LongStacks.snapshot(stack);
    }

    @ModifyVariable(method = {"triggerSlotListeners", "synchronizeSlotToRemote"}, at = @At("HEAD"), argsOnly = true)
    private Supplier<ItemStack> copyWithOverflow(Supplier<ItemStack> copy, int slot, ItemStack stack) {
        return LongStacks.hasOverflow(stack) ? () -> LongStacks.snapshot(stack) : copy;
    }

    // Forge's second look at whether a slot changed compares the int counts.
    @Redirect(method = "synchronizeSlotToRemote", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/item/ItemStack;equals(Lnet/minecraft/world/item/ItemStack;Z)Z"))
    private boolean compareOverflow(ItemStack stack, ItemStack remote, boolean limitTags) {
        return stack.equals(remote, limitTags) && LongStacks.sameOverflow(stack, remote);
    }

    @Inject(method = "setCarried", at = @At("HEAD"))
    private void keepOverflow(ItemStack stack, CallbackInfo ci) {
        biggerstacks$replaced = LostOverflow.remember(biggerstacks$replaced, carried, stack, owner -> owner == this);
        LongStacks.placed(carried, stack, this);
    }

    @Inject(method = "removed", at = @At("RETURN"))
    private void giveBackOnClose(Player player, CallbackInfo ci) {
        LostOverflow.giveBack(player, this);
    }

    @Override
    public void biggerstacks$remember(ItemStack old, ItemStack now, Predicate<Object> isSource) {
        biggerstacks$replaced = LostOverflow.remember(biggerstacks$replaced, old, now, isSource);
    }

    @Override
    public List<LostOverflow.Replaced> biggerstacks$takeReplaced() {
        List<LostOverflow.Replaced> replaced = biggerstacks$replaced;
        biggerstacks$replaced = null;
        return replaced;
    }
}
