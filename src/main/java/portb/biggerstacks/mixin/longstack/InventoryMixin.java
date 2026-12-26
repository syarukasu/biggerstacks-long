/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LostOverflow;

@Mixin(Inventory.class)
public abstract class InventoryMixin implements LostOverflow.Source {
    @Shadow
    @Final
    public Player player;
    @Shadow
    public int selected;
    @Shadow
    @Final
    private List<NonNullList<ItemStack>> compartments;

    @Unique
    private List<LostOverflow.Replaced> biggerstacks$replaced;

    @Shadow
    public abstract ItemStack getItem(int slot);

    @Shadow
    public abstract void setItem(int slot, ItemStack stack);

    @Shadow
    public abstract int getFreeSlot();

    @Shadow
    public abstract boolean add(ItemStack stack);

    @Inject(method = "setItem", at = @At("HEAD"))
    private void rememberReplaced(int slot, ItemStack stack, CallbackInfo ci) {
        biggerstacks$replaced = LostOverflow.remember(biggerstacks$replaced, getItem(slot), stack,
                owner -> compartments.stream().anyMatch(list -> list == owner));
    }

    @Override
    public List<LostOverflow.Replaced> biggerstacks$takeReplaced() {
        List<LostOverflow.Replaced> replaced = biggerstacks$replaced;
        biggerstacks$replaced = null;
        return replaced;
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void addLongStack(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.isEmpty() || stack.isDamaged() || LongStacks.limit(stack) <= LongStacks.WINDOW) {
            return;
        }
        long before = LongStacks.total(stack);
        if (slot >= 0) {
            biggerstacks$addTo(slot, stack);
        } else {
            biggerstacks$mergeInto(selected, stack);
            biggerstacks$mergeInto(Inventory.SLOT_OFFHAND, stack);
            for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
                biggerstacks$mergeInto(i, stack);
            }
            int free = stack.isEmpty() ? -1 : getFreeSlot();
            if (free >= 0) {
                biggerstacks$addTo(free, stack);
            }
        }
        boolean moved = LongStacks.total(stack) < before;
        if (!moved && player.getAbilities().instabuild) {
            LongStacks.setTotal(stack, 0);
            moved = true;
        }
        cir.setReturnValue(moved);
    }

    @Unique
    private void biggerstacks$mergeInto(int slot, ItemStack stack) {
        if (!stack.isEmpty() && ItemStack.isSameItemSameTags(getItem(slot), stack)) {
            biggerstacks$addTo(slot, stack);
        }
    }

    @Unique
    private void biggerstacks$addTo(int slot, ItemStack stack) {
        ItemStack inSlot = getItem(slot);
        if (inSlot.isEmpty()) {
            setItem(slot, LongStacks.split(stack, LongStacks.limit(stack)));
            getItem(slot).setPopTime(5);
        } else {
            long moved = Math.min(LongStacks.total(stack), LongStacks.limit(stack) - LongStacks.total(inSlot));
            if (moved > 0) {
                LongStacks.shrink(stack, moved);
                LongStacks.grow(inSlot, moved);
                inSlot.setPopTime(5);
            }
        }
    }

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"), cancellable = true)
    private void placeLongStackBack(ItemStack stack, boolean sendPacket, CallbackInfo ci) {
        if (LongStacks.hasOverflow(stack)) {
            add(stack);
            if (!stack.isEmpty()) {
                player.drop(stack, false);
            }
            ci.cancel();
        }
    }
}
