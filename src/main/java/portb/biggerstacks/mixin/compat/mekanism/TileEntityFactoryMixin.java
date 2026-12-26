/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import java.util.ArrayList;
import java.util.List;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.common.inventory.slot.FactoryInputInventorySlot;
import mekanism.common.tile.factory.TileEntityFactory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/**
 * A factory's auto-sort adds up its input slots in an int. This one takes over when they hold more than the window.
 * Of several injections at the head the one with the lowest priority runs first: this one has to come before other mods'
 * replacements of the same method, which count in ints as well.
 */
@Mixin(value = TileEntityFactory.class, remap = false, priority = 500)
public abstract class TileEntityFactoryMixin {
    @Shadow
    protected TileEntityFactory.ProcessInfo[] processInfoSlots;

    @Shadow
    public abstract boolean inputProducesOutput(int process, ItemStack input, IInventorySlot output, IInventorySlot secondary, boolean updateCache);

    @Shadow
    protected abstract MekanismRecipe getRecipeForInput(int process, ItemStack input, IInventorySlot output, IInventorySlot secondary, boolean updateCache);

    @Shadow
    protected abstract int getNeededInput(MekanismRecipe recipe, ItemStack input);

    @Inject(method = "sortInventory", at = @At("HEAD"), cancellable = true)
    private void sortLongStacks(CallbackInfo ci) {
        long total = 0;
        for (TileEntityFactory.ProcessInfo process : processInfoSlots) {
            ItemStack stack = process.inputSlot().getStack();
            if (LongStacks.hasOverflow(stack)) {
                total = Long.MAX_VALUE;
                break;
            }
            total += stack.getCount();
        }
        if (total <= LongStacks.WINDOW) {
            return;
        }
        boolean[] done = new boolean[processInfoSlots.length];
        for (int i = 0; i < processInfoSlots.length; i++) {
            if (!done[i] && !processInfoSlots[i].inputSlot().isEmpty()) {
                biggerstacks$share(i, done);
            }
        }
        ci.cancel();
    }

    /** Shares the item of one process evenly, in whole recipes, with the others that hold it or could work on it. */
    @Unique
    private void biggerstacks$share(int first, boolean[] done) {
        TileEntityFactory.ProcessInfo source = processInfoSlots[first];
        ItemStack kind = LongStacks.copyWithTotal(source.inputSlot().getStack(), 1);
        List<FactoryInputInventorySlot> slots = new ArrayList<>();
        long total = 0;
        boolean countable = true;
        for (int i = first; i < processInfoSlots.length; i++) {
            ItemStack stack = processInfoSlots[i].inputSlot().getStack();
            if (!done[i] && LongStorage.canStack(kind, stack)) {
                done[i] = true;
                slots.add(processInfoSlots[i].inputSlot());
                long count = LongStacks.total(stack);
                countable &= count <= Long.MAX_VALUE - total;
                total += count;
            }
        }
        if (!countable) {
            return; // more than a long in all: there is no point in sorting full slots
        }

        ItemStack input = LongStacks.copyWithTotal(kind, Math.min(total, LongStacks.WINDOW));
        MekanismRecipe recipe = getRecipeForInput(source.process(), input, source.outputSlot(), source.secondaryOutputSlot(), true);
        int needed = recipe == null ? 1 : Math.max(1, getNeededInput(recipe, input));
        for (int i = 0; i < processInfoSlots.length && slots.size() < total / needed; i++) {
            TileEntityFactory.ProcessInfo process = processInfoSlots[i];
            if (!done[i] && process.inputSlot().isEmpty()
                    && inputProducesOutput(process.process(), kind, process.outputSlot(), process.secondaryOutputSlot(), true)) {
                done[i] = true;
                slots.add(process.inputSlot());
            }
        }
        if (slots.size() < 2) {
            return;
        }

        long share = total / slots.size();
        share -= share % needed;
        long rest = total - share * slots.size();
        if (share > LongStacks.limit(kind) - needed) {
            return; // all but full
        }
        for (FactoryInputInventorySlot slot : slots) {
            long more = Math.min(rest, needed);
            rest -= more;
            long amount = share + more;
            ItemStack stack = slot.getStack();
            if (LongStacks.total(stack) == amount) {
                continue;
            }
            if (amount <= 0) {
                slot.setStackUnchecked(ItemStack.EMPTY);
            } else if (stack.isEmpty()) {
                slot.setStackUnchecked(LongStacks.copyWithTotal(kind, amount));
            } else {
                LongStacks.setTotal(stack, amount);
                slot.onContentsChanged();
            }
        }
    }
}
