/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import java.util.List;
import java.util.UUID;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.SelectedWindowData;
import mekanism.common.inventory.container.slot.HotBarSlot;
import mekanism.common.inventory.container.slot.IInsertableSlot;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.slot.MainInventorySlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.compat.MekanismSlots;

/** Shift clicks, in the order Mekanism tries the slots, but with all of a long stack at once. */
@Mixin(MekanismContainer.class)
public abstract class MekanismContainerMixin extends AbstractContainerMenu {
    @Shadow(remap = false)
    @Final
    protected List<InventoryContainerSlot> inventoryContainerSlots;
    @Shadow(remap = false)
    @Final
    protected List<MainInventorySlot> mainInventorySlots;
    @Shadow(remap = false)
    @Final
    protected List<HotBarSlot> hotBarSlots;

    private MekanismContainerMixin() {
        super(null, 0);
    }

    @Shadow(remap = false)
    public abstract SelectedWindowData getSelectedWindow();

    @Shadow(remap = false)
    public abstract SelectedWindowData getSelectedWindow(UUID player);

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void moveLongStack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || LongStacks.limit(stack) <= LongStacks.WINDOW || !slot.mayPickup(player)) {
            return;
        }
        SelectedWindowData window = player.level().isClientSide ? getSelectedWindow() : getSelectedWindow(player.getUUID());
        if (slot instanceof IInsertableSlot insertable && !insertable.exists(window)) {
            return;
        }
        long total = LongStacks.total(stack);
        long rest = total;
        if (slot instanceof InventoryContainerSlot) {
            rest = biggerstacks$fill(hotBarSlots, slot, rest, false, window);
            rest = biggerstacks$fill(mainInventorySlots, slot, rest, false, window);
            rest = biggerstacks$fill(hotBarSlots, slot, rest, true, window);
            rest = biggerstacks$fill(mainInventorySlots, slot, rest, true, window);
        } else {
            rest = biggerstacks$fill(inventoryContainerSlots, slot, rest, false, window);
            if (rest > 0) {
                rest = biggerstacks$fill(inventoryContainerSlots, slot, rest, true, window);
            }
            if (rest == total) {
                List<? extends Slot> others = slot instanceof HotBarSlot ? mainInventorySlots : hotBarSlots;
                rest = biggerstacks$fill(others, slot, rest, false, window);
                rest = biggerstacks$fill(others, slot, rest, true, window);
            }
        }
        if (rest < total) {
            slot.onTake(player, LongStacks.take(slot, total - rest));
        }
        // Everything that fits is moved, so there is nothing to repeat.
        cir.setReturnValue(ItemStack.EMPTY);
    }

    /** Adds up to {@code amount} of the source's item to the slots that are empty, or that are not. */
    @Unique
    private static long biggerstacks$fill(List<? extends Slot> targets, Slot source, long amount, boolean empty, SelectedWindowData window) {
        ItemStack stack = source.getItem();
        for (Slot target : targets) {
            if (amount <= 0) {
                break;
            }
            if (target == source || target.hasItem() == empty || !((IInsertableSlot) target).exists(window)) {
                continue;
            }
            long moved = Math.min(amount, MekanismSlots.room(target, stack));
            if (moved > 0) {
                LongStacks.put(target, stack, moved);
                amount -= moved;
            }
        }
        return amount;
    }
}
