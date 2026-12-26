/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.world.item.ItemStack;
import portb.biggerstacks.BiggerStacks;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;

/**
 * Auto-sort for the factories of Mekanism's add-ons. Each of them has its own copy of Mekanism's code, which adds up
 * the input slots in an int: three full slots are too many for it, and it throws away what it cannot count.
 */
public final class AddonFactories {
    // Every copy has its own record types in an array of this name.
    private static final String PROCESSES = "processInfoSlots";
    private static final Map<Class<?>, Field> FIELDS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> INPUTS = new ConcurrentHashMap<>();
    private static final Set<Class<?>> UNSUPPORTED = ConcurrentHashMap.newKeySet();

    private AddonFactories() {
    }

    /** @return whether the add-on's own code must not run, as an int is too small for the sum. */
    public static boolean sort(Object factory) {
        List<BasicInventorySlot> inputs = inputs(factory);
        if (inputs == null) {
            return tooMuchForAnInt(factory);
        }
        long total = 0;
        boolean overflow = false;
        for (BasicInventorySlot slot : inputs) {
            overflow |= LongStacks.hasOverflow(slot.getStack());
            total += slot.getStack().getCount();
        }
        if (!overflow && total <= Integer.MAX_VALUE) {
            return false;
        }
        boolean[] done = new boolean[inputs.size()];
        for (int i = 0; i < done.length; i++) {
            if (!done[i] && !inputs.get(i).isEmpty()) {
                share(inputs, i, done);
            }
        }
        return true;
    }

    /** For a factory of an unknown build: its own sort may go on, unless it would throw items away. */
    private static boolean tooMuchForAnInt(Object factory) {
        long total = 0;
        if (factory instanceof TileEntityMekanism tile) {
            for (IInventorySlot slot : tile.getInventorySlots(null)) {
                if (slot instanceof InputInventorySlot) {
                    if (LongStacks.hasOverflow(slot.getStack())) {
                        return true;
                    }
                    total += slot.getStack().getCount();
                }
            }
        }
        return total > Integer.MAX_VALUE;
    }

    private static void share(List<BasicInventorySlot> inputs, int first, boolean[] done) {
        ItemStack kind = LongStacks.copyWithTotal(inputs.get(first).getStack(), 1);
        List<BasicInventorySlot> slots = new ArrayList<>();
        long total = 0;
        for (int i = first; i < done.length; i++) {
            ItemStack stack = inputs.get(i).getStack();
            if (!done[i] && LongStorage.canStack(kind, stack)) {
                done[i] = true;
                slots.add(inputs.get(i));
                long count = LongStacks.total(stack);
                if (count > Long.MAX_VALUE - total) {
                    return; // more than a long in all: there is no point in sorting full slots
                }
                total += count;
            }
        }
        for (int i = 0; i < done.length; i++) {
            BasicInventorySlot slot = inputs.get(i);
            // The slot asks the factory whether this process can use the item.
            if (!done[i] && slot.isEmpty() && slot.insertItem(kind, Action.SIMULATE, AutomationType.INTERNAL).isEmpty()) {
                done[i] = true;
                slots.add(slot);
            }
        }
        long share = total / slots.size();
        long rest = total % slots.size();
        for (BasicInventorySlot slot : slots) {
            if (share >= MekanismSlots.limit(slot, kind)) {
                return; // all but full
            }
        }
        for (BasicInventorySlot slot : slots) {
            long amount = rest-- > 0 ? share + 1 : share;
            if (LongStacks.total(slot.getStack()) != amount) {
                slot.setStack(LongStacks.copyWithTotal(kind, amount));
            }
        }
    }

    private static List<BasicInventorySlot> inputs(Object factory) {
        Class<?> factoryClass = factory.getClass();
        if (UNSUPPORTED.contains(factoryClass)) {
            return null;
        }
        try {
            Object processes = FIELDS.computeIfAbsent(factoryClass, AddonFactories::field).get(factory);
            if (processes == null) {
                return null;
            }
            List<BasicInventorySlot> inputs = new ArrayList<>();
            for (int i = 0; i < Array.getLength(processes); i++) {
                Object process = Array.get(processes, i);
                inputs.add((BasicInventorySlot) INPUTS.computeIfAbsent(process.getClass(), AddonFactories::input).invoke(process));
            }
            return inputs;
        } catch (ReflectiveOperationException | IllegalStateException | ClassCastException changed) {
            if (UNSUPPORTED.add(factoryClass)) {
                BiggerStacks.LOGGER.warn("No auto-sort of long stacks for the unknown factory {}", factoryClass.getName(), changed);
            }
            return null;
        }
    }

    private static Field field(Class<?> factory) {
        for (Class<?> type = factory; type != null && type != TileEntityMekanism.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(PROCESSES);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException elsewhere) {
                // in a superclass
            }
        }
        throw new IllegalStateException("No " + PROCESSES + " in " + factory.getName());
    }

    private static Method input(Class<?> process) {
        try {
            Method method = process.getDeclaredMethod("inputSlot");
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException changed) {
            throw new IllegalStateException("No input slot in " + process.getName(), changed);
        }
    }
}
