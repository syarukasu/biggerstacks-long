/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToLongBiFunction;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import portb.biggerstacks.config.ServerConfig;

/**
 * Which storages may hold more than the window: those that keep the stack objects themselves and save them with
 * {@code ItemStack.save}. Everything else holds up to the window, as upstream does.
 */
public final class LongStorage {
    // Exact classes: a subclass may store its items in some other way.
    private static final Set<Class<?>> CONTAINERS = Set.of(
            Inventory.class, PlayerEnderChestContainer.class, SimpleContainer.class, CompoundContainer.class,
            ChestBlockEntity.class, TrappedChestBlockEntity.class, BarrelBlockEntity.class,
            FurnaceBlockEntity.class, BlastFurnaceBlockEntity.class, SmokerBlockEntity.class,
            ShulkerBoxBlockEntity.class, HopperBlockEntity.class, DispenserBlockEntity.class,
            DropperBlockEntity.class, MinecartChest.class, MinecartHopper.class, ChestBoat.class);

    /** Containers of other mods whose code is known to keep and drop the stacks themselves. */
    private static final ClassValue<Boolean> KNOWN_CONTAINER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return CONTAINERS.contains(type)
                    // The input of a stonecutter, an anonymous class in both mappings.
                    || type.getEnclosingClass() == StonecutterMenu.class && type.getSuperclass() == SimpleContainer.class
                    || type.getName().startsWith("com.progwml6.ironchest.common.block.")
                    && RandomizableContainerBlockEntity.class.isAssignableFrom(type);
        }
    };

    /** Slots of other mods, by the compat classes: the limit for a stack, or -1 for a slot they do not know. */
    private static final List<ToLongBiFunction<Slot, ItemStack>> SLOT_RULES = new CopyOnWriteArrayList<>();

    private static final List<HandlerRule> HANDLER_RULES = new CopyOnWriteArrayList<>();

    private static final Set<String> STORAGE_METHODS = Set.of(
            "getStackInSlot", "setStackInSlot", "insertItem", "extractItem", "getStackLimit", "serializeNBT", "deserializeNBT");

    /** Whether an ItemStackHandler class leaves the storing itself to ItemStackHandler. */
    private static final ClassValue<Boolean> STANDARD_HANDLER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                for (Class<?> c = type; c != ItemStackHandler.class; c = c.getSuperclass()) {
                    for (Method method : c.getDeclaredMethods()) {
                        if (STORAGE_METHODS.contains(method.getName())) {
                            return false;
                        }
                    }
                }
                return true;
            } catch (LinkageError unreadable) {
                return false;
            }
        }
    };

    private LongStorage() {
    }

    public static void addSlotRule(ToLongBiFunction<Slot, ItemStack> rule) {
        SLOT_RULES.add(rule);
    }

    public static boolean isLong(Container container) {
        if (container instanceof CraftingGrid grid && container.getClass() == TransientCraftingContainer.class) {
            // Menus of other mods may take care of their grids in some other way.
            Class<?> menu = grid.biggerstacks$getMenu() == null ? null : grid.biggerstacks$getMenu().getClass();
            return menu == CraftingMenu.class || menu == InventoryMenu.class;
        }
        return KNOWN_CONTAINER.get(container.getClass());
    }

    public static boolean isLong(IItemHandler handler) {
        if (handler instanceof ItemStackHandler) {
            return ServerConfig.get().longItemHandlers.get() && STANDARD_HANDLER.get(handler.getClass());
        }
        return handler instanceof InvWrapper wrapper && isLong(wrapper.getInv());
    }

    /** The limit of a handler that is not one of Forge's or vanilla's, by the compat classes, or -1. */
    public interface HandlerRule {
        long limit(IItemHandler handler, int slot, ItemStack stack);
    }

    public static void addHandlerRule(HandlerRule rule) {
        HANDLER_RULES.add(rule);
    }

    /**
     * The most items of this kind a slot of the handler may hold if it keeps long stacks, else -1. Such a slot returns
     * the stack it really holds from {@code getStackInSlot}.
     */
    public static long limit(IItemHandler handler, int slot, ItemStack stack) {
        for (HandlerRule rule : HANDLER_RULES) {
            long limit = rule.limit(handler, slot, stack);
            if (limit >= 0) {
                return limit > LongStacks.WINDOW ? limit : -1;
            }
        }
        boolean known = handler instanceof SidedInvWrapper sided ? isLong(((SidedInvWrapperAccess) sided).biggerstacks$getInv()) : isLong(handler);
        long limit = LongStacks.limit(stack);
        return known && limit > LongStacks.WINDOW && handler.getSlotLimit(slot) >= LongStacks.WINDOW ? limit : -1;
    }

    private static boolean isLong(Slot slot) {
        if (slot instanceof SlotItemHandler handlerSlot) {
            return isLong(handlerSlot.getItemHandler());
        }
        int index = slot.getContainerSlot();
        return isLong(slot.container)
                && index >= 0 && index < slot.container.getContainerSize()
                // Slots of other mods may show something else than their container.
                && slot.container.getItem(index) == slot.getItem();
    }

    /** The most items of this kind the slot may hold. */
    public static long limit(Slot slot, ItemStack stack) {
        int visible = Math.min(slot.getMaxStackSize(stack), LongStacks.WINDOW);
        if (visible < LongStacks.WINDOW) {
            return visible;
        }
        for (ToLongBiFunction<Slot, ItemStack> rule : SLOT_RULES) {
            long limit = rule.applyAsLong(slot, stack);
            if (limit >= 0) {
                return limit;
            }
        }
        long limit = LongStacks.limit(stack);
        return limit > LongStacks.WINDOW && isLong(slot) ? limit : visible;
    }

    /** Whether adding so many items would fill a slot's window, and the slot has room beyond it. */
    public static boolean hasRoomBeyondWindow(ItemStack existing, int adding, int slotLimit) {
        return (long) existing.getCount() + adding > LongStacks.WINDOW
                && !existing.isEmpty()
                && slotLimit >= LongStacks.WINDOW
                && LongStacks.total(existing) < LongStacks.limit(existing);
    }

    /**
     * Inserts into a stack whose window is full or fills up, as {@code IItemHandler.insertItem} would.
     * Callers only know the int count, so no more than that is taken.
     */
    public static ItemStack insertBeyondWindow(ItemStack existing, ItemStack stack, boolean simulate) {
        int count = stack.getCount();
        int moved = (int) Math.min(count, LongStacks.limit(existing) - LongStacks.total(existing));
        if (!simulate) {
            LongStacks.grow(existing, moved);
        }
        return moved == count ? ItemStack.EMPTY : stack.copyWithCount(count - moved);
    }

    public static boolean canStack(ItemStack existing, ItemStack stack) {
        return !stack.isEmpty() && ItemHandlerHelper.canItemStacksStack(stack, existing);
    }
}
