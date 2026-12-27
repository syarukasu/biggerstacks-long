package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.MAX;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import com.mojang.authlib.GameProfile;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import portb.biggerstacks.longstack.compat.SortGuard;

/** The ways sorting mods work, each with int counts, as their server side does it. */
final class SortGuardTest {
    private interface Sort {
        void sort(List<Slot> slots);
    }

    private final ServerLevel level;
    private final BlockPos pos;
    private final FakePlayer player;
    private final Container chest;
    private final Container other;
    private final ChestMenu menu;

    private SortGuardTest(ServerLevel level) {
        this.level = level;
        pos = new BlockPos(level.getSharedSpawnPos().getX() + 70, 200, level.getSharedSpawnPos().getZ());
        level.getChunkAt(pos);
        player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "guarded"));
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        chest = (Container) MachineTest.place(level, pos, "minecraft:chest");
        other = (Container) MachineTest.place(level, pos.above(3), "minecraft:chest");
        menu = ChestMenu.threeRows(81, player.getInventory(), chest);
        player.containerMenu = menu;
    }

    static void run(ServerLevel level) {
        SortGuardTest test = new SortGuardTest(level);
        Map<String, Sort> sorts = new LinkedHashMap<>();
        sorts.put("clear, then set", SortGuardTest::clearThenSet);
        sorts.put("count in an int", SortGuardTest::countInInt);
        sorts.put("extract and insert", SortGuardTest::extractAndInsert);
        sorts.put("copies of a merged list", SortGuardTest::mergeInPlace);
        sorts.put("swap", SortGuardTest::swap);
        sorts.put("everything vanishes", slots -> slots.forEach(slot -> slot.set(ItemStack.EMPTY)));
        sorts.put("drops what is left", test::dropLeftovers);
        sorts.forEach(test::sort);
        test.notSorts();
        check("names", "true true true true false false", SortGuard.isSort("invtweaks.network.PacketSortInv") + " " + SortGuard.isSort("inventorysorter:net") + " "
                + SortGuard.isSort("x.Organizer") + " " + SortGuard.isSort("TIDY") + " " + SortGuard.isSort("ae2:main") + " " + SortGuard.isSort("mekanism.common.network.to_server.PacketGuiInteract"));
        MachineTest.clear(level, test.pos.above(3));
        MachineTest.clear(level, test.pos);
    }

    private void fill() {
        chest.clearContent();
        other.clearContent();
        player.getInventory().clearContent();
        for (int side = 0; side < 2; side++) {
            Container to = side == 0 ? chest : player.getInventory();
            int start = side == 0 ? 0 : 9;
            Object[][] items = {{3, Items.DIRT, BIG}, {4, Items.DIRT, W}, {5, Items.DIRT, W}, {6, Items.DIRT, W}, {8, Items.STONE, MAX}, {9, Items.STONE, MAX - 5}, {15, Items.IRON_INGOT, 40L},
                    {16, Items.SAND, W}, {17, Items.SAND, W}, {18, Items.SAND, W}, {20, Items.STONE, 3L}, {22, Items.IRON_SWORD, 1L}};
            for (Object[] entry : items) {
                to.setItem(start + (int) entry[0], of(new ItemStack((Item) entry[1]), (long) entry[2]));
            }
        }
    }

    private Map<String, BigInteger> all() {
        Map<String, BigInteger> all = new TreeMap<>();
        for (Container container : new Container[]{chest, player.getInventory(), other}) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                add(all, container.getItem(i));
            }
        }
        add(all, menu.getCarried());
        // Entities join a chunk at once, even if it does not tick.
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16))) {
            add(all, item.getItem());
        }
        return all;
    }

    private static void add(Map<String, BigInteger> all, ItemStack stack) {
        if (!stack.isEmpty()) {
            all.merge(stack.getItem().toString(), BigInteger.valueOf(total(stack)), BigInteger::add);
        }
    }

    private void tick() {
        for (int i = 0; i < 2; i++) {
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        }
    }

    private void sort(String name, Sort sort) {
        for (boolean own : new boolean[]{false, true}) {
            fill();
            Map<String, BigInteger> before = all();
            List<Slot> slots = menu.slots.stream().filter(slot -> slot.container instanceof Inventory == own).toList();
            for (int i = 1; i <= 3; i++) {
                SortGuard.run(player, true, () -> sort.sort(slots));
                tick();
                check("sort guard, " + name + (own ? ", inventory " : ", chest ") + i, before.toString(), all().toString());
            }
            check("sort guard, " + name + ": nothing dropped", 0, level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16)).size());
        }
    }

    /** What moves items out must stay as it is, or they would be doubled. */
    private void notSorts() {
        fill();
        Map<String, BigInteger> before = all();
        SortGuard.run(player, true, () -> {
            // "Sorts" the player's items into a chest nearby.
            IItemHandler to = new InvWrapper(other);
            for (int i = 9; i < 36; i++) {
                ItemStack rest = player.getInventory().getItem(i).copy();
                for (int j = 0; j < 27 && !rest.isEmpty(); j++) {
                    rest = to.insertItem(j, rest, false);
                }
                player.getInventory().setItem(i, rest);
            }
        });
        tick();
        Map<String, BigInteger> after = all();
        check("a sort into another chest makes nothing", true, before.entrySet().stream().allMatch(entry -> after.getOrDefault(entry.getKey(), BigInteger.ZERO).compareTo(entry.getValue()) <= 0));
        check("a sort into another chest loses nothing", before.toString(), after.toString());

        fill();
        Map<String, BigInteger> full = all();
        SortGuard.run(player, false, () -> menu.getSlot(15).set(ItemStack.EMPTY));
        full.computeIfPresent("iron_ingot", (key, amount) -> amount.subtract(BigInteger.valueOf(40)));
        check("a packet that takes 40 items", full.toString(), all().toString());
        SortGuard.run(player, false, () -> menu.getSlot(3).getItem().shrink(1000));
        full.computeIfPresent("dirt", (key, amount) -> amount.subtract(BigInteger.valueOf(1000)));
        check("a packet that takes 1000 of a long stack", full.toString(), all().toString());

        fill();
        Map<String, BigInteger> moved = all();
        SortGuard.run(player, false, () -> {
            // Moves a stack by its int count: chest to inventory.
            ItemStack stack = menu.getSlot(3).getItem();
            player.getInventory().setItem(0, stack.copy());
            menu.getSlot(3).set(ItemStack.EMPTY);
        });
        tick();
        check("a packet that moves the window of a stack", moved.toString(), all().toString());
    }

    // ---- Ways to sort

    private static final Comparator<ItemStack> ORDER = Comparator.comparing(stack -> stack.getItem().toString());

    /** Better Chest, Inventory Sort. */
    private static void clearThenSet(List<Slot> slots) {
        List<ItemStack> items = new ArrayList<>();
        for (Slot slot : slots) {
            ItemStack copy = slot.getItem().copy();
            for (ItemStack existing : items) {
                if (existing.getCount() < existing.getMaxStackSize() && ItemStack.isSameItemSameTags(existing, copy)) {
                    int transfer = Math.min(copy.getCount(), existing.getMaxStackSize() - existing.getCount());
                    existing.grow(transfer);
                    copy.shrink(transfer);
                }
            }
            if (!copy.isEmpty()) {
                items.add(copy);
            }
            slot.set(ItemStack.EMPTY);
        }
        items.sort(ORDER);
        for (int i = 0; i < items.size(); i++) {
            slots.get(i).set(items.get(i));
        }
    }

    /** Inventory Sorter, Sophisticated Core. */
    private static void countInInt(List<Slot> slots) {
        Map<Item, Integer> counts = new TreeMap<>(Comparator.comparing(Item::toString));
        for (Slot slot : slots) {
            if (slot.hasItem()) {
                counts.merge(slot.getItem().getItem(), slot.getItem().getCount(), Integer::sum);
            }
        }
        for (Slot slot : slots) {
            slot.set(ItemStack.EMPTY);
        }
        int next = 0;
        for (var entry : counts.entrySet()) {
            for (int left = entry.getValue(); left > 0; next++) {
                int amount = Math.min(left, new ItemStack(entry.getKey()).getMaxStackSize());
                slots.get(next).set(new ItemStack(entry.getKey(), amount));
                left -= amount;
            }
        }
    }

    /** Quark. */
    private static void extractAndInsert(List<Slot> slots) {
        IItemHandler handler = new InvWrapper(slots.get(0).container);
        List<ItemStack> items = new ArrayList<>();
        slots.forEach(slot -> items.add(slot.getItem().copy()));
        items.removeIf(ItemStack::isEmpty);
        items.sort(ORDER);
        slots.forEach(slot -> handler.extractItem(slot.getContainerSlot(), handler.getSlotLimit(slot.getContainerSlot()), false));
        for (int i = 0; i < items.size(); i++) {
            if (!handler.insertItem(slots.get(i).getContainerSlot(), items.get(i), false).isEmpty()) {
                return;
            }
        }
    }

    /** Sort It Out. */
    private static void mergeInPlace(List<Slot> slots) {
        for (int to = 0; to < slots.size(); to++) {
            for (int from = to + 1; from < slots.size(); from++) {
                ItemStack a = slots.get(to).getItem();
                ItemStack b = slots.get(from).getItem();
                if (a.isEmpty() || !ItemStack.isSameItemSameTags(a, b)) {
                    continue;
                }
                int sum = a.getCount() + b.getCount();
                if (sum <= a.getMaxStackSize()) {
                    slots.get(from).set(ItemStack.EMPTY);
                    slots.get(to).set(a.copyWithCount(sum));
                } else {
                    slots.get(from).set(b.copyWithCount(sum - a.getMaxStackSize()));
                    slots.get(to).set(a.copyWithCount(a.getMaxStackSize()));
                }
            }
        }
    }

    /** Client Sort. */
    private static void swap(List<Slot> slots) {
        for (int i = 0; i < slots.size() / 2; i++) {
            ItemStack stack = slots.get(i).getItem();
            Slot other = slots.get(slots.size() - 1 - i);
            slots.get(i).setByPlayer(other.getItem());
            other.setByPlayer(stack);
        }
    }

    private void dropLeftovers(List<Slot> slots) {
        List<ItemStack> items = new ArrayList<>();
        for (Slot slot : slots) {
            items.add(slot.getItem().copy());
            slot.set(ItemStack.EMPTY);
        }
        items.removeIf(ItemStack::isEmpty);
        for (int i = 0; i < items.size(); i++) {
            if (i < 4) {
                slots.get(i).set(items.get(i));
            } else {
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), items.get(i)));
            }
        }
    }
}
