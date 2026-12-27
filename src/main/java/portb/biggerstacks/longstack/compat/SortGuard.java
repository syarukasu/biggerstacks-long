/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack.compat;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;
import portb.biggerstacks.longstack.LongStackAccess;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongStorage;
import portb.biggerstacks.longstack.StackData;

/**
 * Keeps mods that sort inventories from losing what does not fit an int, whatever way they do it. Such a mod sends a
 * packet, and its server side rearranges the stacks of the open menu. All items there are counted before and after
 * that. If some are missing after a sort, everything goes back to where it was and is sorted here instead; after
 * anything else, only overflow that was demonstrably left behind goes back.
 */
public final class SortGuard {
    private static final BigInteger INT_RANGE = BigInteger.ONE.shiftLeft(32);
    private static final StackWalker CALLERS = StackWalker.getInstance();

    /** The packet a network thread is handling. */
    private static final ThreadLocal<Packet> PACKET = new ThreadLocal<>();
    /** What the server thread is doing. */
    private static final ThreadLocal<SortGuard> ACTIVE = new ThreadLocal<>();

    private static final class Packet {
        final ServerPlayer player;
        boolean sorts;

        Packet(ServerPlayer player, boolean sorts) {
            this.player = player;
            this.sorts = sorts;
        }
    }

    private record Kind(Item item, @Nullable CompoundTag tag) {
        static Kind of(ItemStack stack) {
            return new Kind(stack.getItem(), stack.getTag());
        }
    }

    /** A slot and what was in it. */
    private static final class Place {
        final Slot slot;
        final ItemStack stack;
        final ItemStack snapshot;
        final long total;
        final boolean view;
        final int placements;

        Place(Slot slot) {
            this.slot = slot;
            stack = slot.getItem();
            total = LongStacks.total(stack);
            snapshot = stack.isEmpty() ? ItemStack.EMPTY : LongStacks.copyWithTotal(stack, total);
            view = LongStacks.isView(stack);
            StackData data = data(stack);
            placements = data == null ? 0 : data.placements;
        }

        boolean isPlayers() {
            return slot.container instanceof Inventory;
        }

        boolean changed() {
            ItemStack now = slot.getItem();
            return LongStacks.total(now) != total || !ItemStack.isSameItemSameTags(now, snapshot);
        }

        /** Whether the stack was taken out by code that only saw its window, and still has the rest. */
        boolean leftBehind(Set<ItemStack> present) {
            StackData data = data(stack);
            return !view && data != null && data.overflow > 0 && data.placements == placements && !present.contains(stack);
        }
    }

    private final ServerPlayer player;
    private final AbstractContainerMenu menu;
    private final boolean sorts;
    private final List<Place> places = new ArrayList<>();
    private final ItemStack carried;
    private final long carriedTotal;
    private final ItemStack carriedSnapshot;
    private final List<ItemEntity> dropped = new ArrayList<>();
    private boolean blockChanged;

    private SortGuard(ServerPlayer player, boolean sorts) {
        this.player = player;
        this.sorts = sorts;
        menu = player.containerMenu;
        carried = menu.getCarried();
        carriedTotal = LongStacks.total(carried);
        carriedSnapshot = LongStacks.snapshot(carried);
    }

    // ---- When

    public static void beginPacket(ServerPlayer player, String channel) {
        PACKET.set(new Packet(player, isSort(channel)));
    }

    public static void messageType(Class<?> type) {
        Packet packet = PACKET.get();
        if (packet != null) {
            packet.sorts |= isSort(type.getName());
        }
    }

    public static void endPacket() {
        PACKET.remove();
    }

    /** Called with everything that is to run on the server's thread. */
    public static Runnable wrap(Object executor, Runnable task) {
        Packet packet = PACKET.get();
        if (packet == null || !(executor instanceof MinecraftServer)) {
            return task;
        }
        ServerPlayer player = packet.player;
        boolean sorts = packet.sorts || isSort(task.getClass().getName())
                || CALLERS.walk(frames -> frames.limit(24).anyMatch(frame -> !isOurs(frame.getClassName()) && isSort(frame.getClassName())));
        return () -> run(player, sorts, task);
    }

    private static boolean isOurs(String name) {
        return name.startsWith("portb.biggerstacks.");
    }

    public static boolean isSort(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("sort") || lower.contains("organiz") || lower.contains("tidy");
    }

    public static void run(ServerPlayer player, boolean sorts, Runnable task) {
        SortGuard guard = begin(player, sorts);
        try {
            task.run();
        } finally {
            end(guard);
        }
    }

    /** @return null if there is nothing to look after */
    @Nullable
    public static SortGuard begin(ServerPlayer player, boolean sorts) {
        if (ACTIVE.get() != null || player.containerMenu == null) {
            return null;
        }
        SortGuard guard = new SortGuard(player, sorts);
        if (!guard.collect()) {
            return null;
        }
        ACTIVE.set(guard);
        return guard;
    }

    public static void end(@Nullable SortGuard guard) {
        if (guard != null) {
            ACTIVE.remove();
            // A menu that was closed has put its items elsewhere.
            if (guard.player.containerMenu == guard.menu) {
                guard.check();
            }
        }
    }

    public static void onBlockEntityChanged() {
        SortGuard guard = ACTIVE.get();
        if (guard != null) {
            guard.blockChanged = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onItemDropped(EntityJoinLevelEvent event) {
        SortGuard guard = ACTIVE.get();
        if (guard != null && event.getEntity() instanceof ItemEntity item) {
            guard.dropped.add(item);
        }
    }

    // ---- What

    private static StackData data(ItemStack stack) {
        return ((LongStackAccess) (Object) stack).biggerstacks$getData();
    }

    private boolean collect() {
        Set<Object> known = new HashSet<>();
        Set<ItemStack> stacks = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean large = LongStacks.hasOverflow(carried);
        List<Slot> slots = new ArrayList<>(menu.slots);
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            slots.add(new Slot(inventory, i, 0, 0));
        }
        for (Slot slot : slots) {
            // Some menus show the same place twice.
            Object holder = slot instanceof SlotItemHandler handler ? handler.getItemHandler() : slot.container;
            if (slot.container instanceof ResultContainer || holder == null
                    || slot.container.getContainerSize() + (holder == slot.container ? 0 : 1) > 0
                    && !known.add(List.of(System.identityHashCode(holder), slot.getContainerSlot()))) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && !stacks.add(stack)) {
                continue;
            }
            large |= LongStacks.hasOverflow(stack);
            places.add(new Place(slot));
        }
        return large || sorts;
    }

    private static void count(Map<Kind, BigInteger> counts, ItemStack stack, long total) {
        if (!stack.isEmpty() && total > 0) {
            counts.merge(Kind.of(stack), BigInteger.valueOf(total), BigInteger::add);
        }
    }

    private void check() {
        Map<Kind, BigInteger> missing = new HashMap<>();
        for (Place place : places) {
            count(missing, place.snapshot, place.total);
        }
        count(missing, carriedSnapshot, carriedTotal);
        Map<Kind, BigInteger> now = new HashMap<>();
        for (Place place : places) {
            count(now, place.slot.getItem(), LongStacks.total(place.slot.getItem()));
        }
        ItemStack cursor = menu.getCarried();
        count(now, cursor, LongStacks.total(cursor));
        for (ItemEntity item : dropped) {
            count(now, item.getItem(), LongStacks.total(item.getItem()));
        }
        now.forEach((kind, amount) -> missing.merge(kind, amount.negate(), BigInteger::add));
        missing.values().removeIf(amount -> amount.signum() == 0);
        if (missing.isEmpty()) {
            return;
        }
        if (sorts && isOnlySort(cursor)) {
            sortAgain();
        } else {
            missing.forEach(this::giveBack);
        }
    }

    /** Whether the items of one side alone were moved, and into nothing else in the world. */
    private boolean isOnlySort(ItemStack cursor) {
        if (LongStacks.total(cursor) != carriedTotal || !ItemStack.isSameItemSameTags(cursor, carriedSnapshot)) {
            return false;
        }
        boolean players = false;
        boolean others = false;
        for (Place place : places) {
            if (place.changed()) {
                players |= place.isPlayers();
                others |= !place.isPlayers();
            }
        }
        return players != others && !(players && blockChanged);
    }

    /** Takes the overflow off a stack that is replaced by a copy. */
    private static void detach(ItemStack stack) {
        if (LongStacks.hasOverflow(stack) && !LongStacks.isView(stack)) {
            LongStacks.setTotal(stack, stack.getCount());
        }
    }

    private void sortAgain() {
        // The order of the items is the other mod's.
        Map<Kind, Integer> order = new HashMap<>();
        List<Place> changed = new ArrayList<>();
        for (Place place : places) {
            if (place.changed()) {
                changed.add(place);
                ItemStack stack = place.slot.getItem();
                if (!stack.isEmpty()) {
                    order.putIfAbsent(Kind.of(stack.copy()), order.size());
                }
            }
        }
        for (ItemEntity item : dropped) {
            item.discard();
        }
        for (Place place : changed) {
            detach(place.slot.getItem());
            place.slot.set(ItemStack.EMPTY);
        }
        for (Place place : changed) {
            detach(place.stack);
            if (!place.snapshot.isEmpty()) {
                place.slot.set(place.snapshot);
            }
        }
        SortingMods.sortAll(changed.stream().map(place -> place.slot).toList(),
                (a, b) -> Integer.compare(order.getOrDefault(Kind.of(a), Integer.MAX_VALUE), order.getOrDefault(Kind.of(b), Integer.MAX_VALUE)));
        menu.broadcastChanges();
    }

    /** Not a sort: gives back what is missing if it is exactly the overflow of the stacks that are gone. */
    private void giveBack(Kind kind, BigInteger missing) {
        if (missing.signum() <= 0) {
            return;
        }
        Set<ItemStack> present = Collections.newSetFromMap(new IdentityHashMap<>());
        places.forEach(place -> present.add(place.slot.getItem()));
        present.add(menu.getCarried());
        BigInteger lost = BigInteger.ZERO;
        List<Place> from = new ArrayList<>();
        for (Place place : places) {
            if (place.snapshot.isEmpty() || !Kind.of(place.snapshot).equals(kind)) {
                continue;
            }
            if (place.leftBehind(present)) {
                lost = lost.add(BigInteger.valueOf(LongStacks.overflow(place.stack)));
                from.add(place);
            } else if (place.view && place.changed()) {
                lost = lost.add(BigInteger.valueOf(place.total - LongStacks.WINDOW));
                from.add(place);
            }
        }
        // It may have added up the windows in an int as well.
        if (lost.signum() == 0 || !missing.equals(lost) && (missing.compareTo(lost) < 0 || missing.subtract(lost).mod(INT_RANGE).signum() != 0)) {
            return;
        }
        ItemStack item = LongStacks.copyWithTotal(from.get(0).snapshot, 1);
        from.forEach(place -> detach(place.stack));
        BigInteger left = missing;
        for (int pass = 0; pass < 2; pass++) {
            for (Place place : pass == 0 ? from : places) {
                ItemStack stack = place.slot.getItem();
                boolean same = !stack.isEmpty() && ItemStack.isSameItemSameTags(stack, item);
                if (left.signum() <= 0 || !place.slot.mayPlace(item) || !same && (pass > 0 || !stack.isEmpty())) {
                    continue;
                }
                long room = LongStorage.limit(place.slot, item) - LongStacks.total(stack);
                if (room > 0) {
                    long amount = left.min(BigInteger.valueOf(room)).longValueExact();
                    LongStacks.put(place.slot, item, amount);
                    left = left.subtract(BigInteger.valueOf(amount));
                }
            }
        }
        while (left.signum() > 0) {
            long amount = left.min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
            ItemStack rest = LongStacks.copyWithTotal(item, amount);
            player.getInventory().add(rest);
            if (!rest.isEmpty()) {
                player.drop(rest, false);
            }
            left = left.subtract(BigInteger.valueOf(amount));
        }
        menu.broadcastChanges();
    }
}
