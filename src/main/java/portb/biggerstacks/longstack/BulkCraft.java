/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeHolder;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;

/**
 * Shift click on an output slot. Vanilla crafts once after the other until the ingredients or the room run out, which
 * takes hours for a billion of them. The first crafts stay vanilla; if there are more, the rest is one calculation.
 */
public final class BulkCraft {
    private static final int VANILLA_CRAFTS = 64;
    /** Where the rest cannot be calculated, a click ends after what fills an inventory in vanilla; the next one goes on. */
    public static final int MOST_CRAFTS = 64 * 36;

    /** Terminals of storage networks look for the ingredients of every single craft. */
    public static final int ITEMS_IN_TERMINALS = 1024;

    // FastWorkbench gives the vanilla menus its own classes, which keep the items as vanilla does.
    private static final String FAST_GRID = "dev.shadowsoffire.fastbench.util.CraftingInventoryExt";
    private static final String FAST_RESULT = "dev.shadowsoffire.fastbench.util.CraftResultSlotExt";

    /** What a mixin on ResultSlot tells. */
    public interface Grid {
        CraftingContainer biggerstacks$getGrid();
    }

    private record Use(ItemStack ingredient, ItemStack back) {
    }

    private BulkCraft() {
    }

    public static boolean isPlainGrid(Container grid) {
        return grid.getClass() == TransientCraftingContainer.class || grid.getClass().getName().equals(FAST_GRID);
    }

    private static boolean isFast(Slot slot) {
        return slot.getClass().getName().equals(FAST_RESULT);
    }

    /** @return whether this was such a click; vanilla has to do all others. */
    public static boolean shiftClick(AbstractContainerMenu menu, int id, Player player) {
        Slot slot = menu.getSlot(id);
        if (!slot.hasItem() || slot.mayPlace(slot.getItem()) || !slot.mayPickup(player)) {
            return false;
        }
        if (isFast(slot)) {
            // One call crafts as long as it can.
            craftRest(menu, slot, player, VANILLA_CRAFTS);
            menu.quickMoveStack(player, id);
            return true;
        }
        ItemStack first = slot.getItem().copy();
        for (int crafts = 1; ; crafts++) {
            ItemStack moved = menu.quickMoveStack(player, id);
            if (moved.isEmpty() || !ItemStack.isSameItem(slot.getItem(), moved) || crafts >= MOST_CRAFTS) {
                return true;
            }
            if (crafts == VANILLA_CRAFTS && ItemStack.matches(first, slot.getItem())) {
                craftRest(menu, slot, player, 1);
            }
        }
    }

    /** All crafts but the last ones, which vanilla does as it empties the slots. */
    private static void craftRest(AbstractContainerMenu menu, Slot slot, Player player, int last) {
        List<Use> uses = uses(menu, slot, player);
        if (uses == null) {
            return;
        }
        long crafts = Long.MAX_VALUE;
        for (Use use : uses) {
            crafts = Math.min(crafts, LongStacks.total(use.ingredient) - last);
            crafts = Math.min(crafts, Long.MAX_VALUE / Math.max(1, use.back.getCount()));
        }
        ItemStack result = slot.getItem().copy();
        List<Slot> targets = new ArrayList<>();
        long room = room(menu, player, result, targets);
        crafts = Math.min(crafts, room / result.getCount());
        if (uses.isEmpty() || crafts <= 0) {
            return;
        }

        long made = crafts * result.getCount();
        ItemStack all = LongStacks.copyWithTotal(result, made);
        for (Slot target : targets) {
            long amount = Math.min(made, LongStorage.limit(target, result) - LongStacks.total(target.getItem()));
            if (amount > 0) {
                LongStacks.put(target, result, amount);
                made -= amount;
            }
        }
        for (Use use : uses) {
            LongStacks.shrink(use.ingredient, crafts);
            if (!use.back.isEmpty()) {
                ItemStack back = LongStacks.copyWithTotal(use.back, crafts * use.back.getCount());
                player.getInventory().add(back);
                if (!back.isEmpty()) {
                    player.drop(back, false);
                }
            }
        }
        all.onCraftedBy(player.level(), player, all.getCount());
        if (slot instanceof Grid grid) {
            ForgeEventFactory.firePlayerCraftingEvent(player, all, grid.biggerstacks$getGrid());
            menu.slotsChanged(grid.biggerstacks$getGrid());
        }
    }

    /** What every craft uses up and gives back, or null if that is not known. */
    private static List<Use> uses(AbstractContainerMenu menu, Slot slot, Player player) {
        List<Use> uses = new ArrayList<>();
        if (menu.getClass() == StonecutterMenu.class) {
            uses.add(new Use(menu.getSlot(StonecutterMenu.INPUT_SLOT).getItem(), ItemStack.EMPTY));
            return uses;
        }
        // Exact classes: others may take their ingredients from elsewhere.
        if (slot.getClass() != ResultSlot.class && !isFast(slot) || !(slot.container instanceof RecipeHolder holder)) {
            return null;
        }
        CraftingContainer grid = ((Grid) slot).biggerstacks$getGrid();
        Recipe<?> recipe = holder.getRecipeUsed();
        if (!isPlainGrid(grid) || recipe == null || recipe.isSpecial()) {
            return null;
        }
        NonNullList<ItemStack> remaining;
        ForgeHooks.setCraftingPlayer(player);
        try {
            remaining = player.level().getRecipeManager().getRemainingItemsFor(RecipeType.CRAFTING, grid, player.level());
        } finally {
            ForgeHooks.setCraftingPlayer(null);
        }
        for (int i = 0; i < remaining.size(); i++) {
            ItemStack ingredient = grid.getItem(i);
            ItemStack back = remaining.get(i);
            if (!back.isEmpty() && (ingredient.isEmpty() || ItemStack.isSameItemSameTags(ingredient, back))) {
                if (ingredient.isEmpty() || back.getCount() != 1) {
                    return null;
                }
                // It comes back as it was: nothing is used up.
            } else if (!ingredient.isEmpty()) {
                uses.add(new Use(ingredient, back));
            }
        }
        return uses;
    }

    /** Slots of the player for the result: first those that have some, then the empty ones. */
    private static long room(AbstractContainerMenu menu, Player player, ItemStack result, List<Slot> targets) {
        long room = 0;
        for (boolean empty : new boolean[]{false, true}) {
            for (Slot slot : menu.slots) {
                ItemStack stack = slot.getItem();
                if (slot.container == player.getInventory() && slot.getContainerSlot() < Inventory.INVENTORY_SIZE && stack.isEmpty() == empty
                        && (empty ? slot.mayPlace(result) : ItemStack.isSameItemSameTags(stack, result))) {
                    long more = Math.max(0, LongStorage.limit(slot, result) - LongStacks.total(stack));
                    room = more > Long.MAX_VALUE - room ? Long.MAX_VALUE : room + more;
                    targets.add(slot);
                }
            }
        }
        return room;
    }
}
