/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.common.MEStorageMenu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;

/** AE2 counts in longs itself, so a terminal takes a stack beyond the window in one go. */
@Mixin(value = MEStorageMenu.class, remap = false)
public abstract class MEStorageMenuMixin extends AEBaseMenu {
    @Shadow
    @Final
    protected IEnergySource powerSource;
    @Shadow
    @Final
    protected MEStorage storage;

    private MEStorageMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
    }

    @Shadow
    protected abstract boolean canInteractWithGrid();

    @Shadow
    public abstract boolean isKeyVisible(AEKey key);

    @Inject(method = "putCarriedItemIntoNetwork", at = @At("HEAD"), cancellable = true)
    private void putLongStack(boolean singleItem, CallbackInfo ci) {
        ItemStack carried = getCarried();
        if (!singleItem && LongStacks.hasOverflow(carried)) {
            setCarried(biggerstacks$insert(carried));
            ci.cancel();
        }
    }

    @Inject(method = "transferStackToMenu", at = @At("HEAD"), cancellable = true)
    private void transferLongStack(ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
        if (LongStacks.hasOverflow(input) && canInteractWithGrid() && isKeyVisible(AEItemKey.of(input))) {
            cir.setReturnValue(biggerstacks$insert(input));
        }
    }

    /** A creative player's middle click: the only place where this method sets a count. */
    @Redirect(method = "handleNetworkInteraction", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V", remap = true))
    private void duplicateFullStack(ItemStack stack, int count) {
        LongStacks.setTotal(stack, count >= LongStacks.WINDOW ? Math.max(count, LongStacks.limit(stack)) : count);
    }

    @Unique
    private ItemStack biggerstacks$insert(ItemStack stack) {
        long inserted = StorageHelper.poweredInsert(powerSource, storage, AEItemKey.of(stack), LongStacks.total(stack), getActionSource());
        LongStacks.shrink(stack, inserted);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }
}
