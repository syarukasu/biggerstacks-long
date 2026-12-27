package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.MAX;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraftforge.registries.ForgeRegistries;
import portb.biggerstacks.longstack.compat.AddonFactories;
import portb.biggerstacks.longstack.compat.MekanismSlots;
import portb.biggerstacks.longstack.compat.SlotSharing;

/** Factories whose slots hold more than a long together. */
final class SharingTest {
    private SharingTest() {
    }

    private static List<BasicInventorySlot> slots(int size, Item item, long... amounts) {
        List<BasicInventorySlot> slots = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            BasicInventorySlot slot = InputInventorySlot.at(null, 0, 0);
            if (i < amounts.length && amounts[i] > 0) {
                slot.setStack(of(new ItemStack(item), amounts[i]));
            }
            slots.add(slot);
        }
        return slots;
    }

    private static BigInteger sum(long... amounts) {
        return Arrays.stream(amounts).mapToObj(BigInteger::valueOf).reduce(BigInteger.ZERO, BigInteger::add);
    }

    private static void even(String name, List<? extends BasicInventorySlot> slots, BigInteger all, int needed) {
        long most = slots.stream().mapToLong(slot -> total(slot.getStack())).max().orElse(0);
        long least = slots.stream().mapToLong(slot -> total(slot.getStack())).min().orElse(0);
        check(name + ": not one more or less", all, SlotSharing.total(slots));
        check(name + ": even", true, most - least <= needed);
    }

    static void run() {
        long[][] amounts = {{MAX, 1}, {MAX, MAX, MAX}, {MAX, 0, 5, MAX - 3, W, W + 1}, {1}, {W, W, W}};
        for (long[] filling : amounts) {
            for (int needed : new int[]{1, 3, 64}) {
                List<BasicInventorySlot> slots = slots(256, Items.STONE, filling);
                SlotSharing.share(slots, new ItemStack(Items.STONE), needed);
                String name = "256 slots, " + Arrays.toString(filling) + " by " + needed;
                even(name, slots, sum(filling), needed);
                long split = slots.stream().filter(slot -> total(slot.getStack()) % needed != 0).count();
                check(name + ": at most one recipe is split", true, split <= 1);
            }
        }

        // All slots full, and all but one item: no room to round up to whole recipes.
        long[] full = new long[256];
        Arrays.fill(full, MAX);
        for (long missing : new long[]{0, 1, 65}) {
            full[7] = MAX - missing;
            for (int needed : new int[]{1, 64}) {
                List<BasicInventorySlot> slots = slots(256, Items.STONE, full);
                SlotSharing.share(slots, new ItemStack(Items.STONE), needed);
                check("256 full slots but for " + missing + " by " + needed, sum(full), SlotSharing.total(slots));
            }
        }

        // More than the limit of 5,000,000,000 iron ingots allows now: nothing may vanish.
        List<BasicInventorySlot> over = slots(4, Items.IRON_INGOT);
        over.get(0).setStack(of(new ItemStack(Items.IRON_INGOT), 30_000_000_000L));
        SlotSharing.share(over, new ItemStack(Items.IRON_INGOT), 1);
        check("over the limit: stays as it is", 30_000_000_000L, total(over.get(0).getStack()));
        over.get(0).setStack(of(new ItemStack(Items.IRON_INGOT), 18_000_000_003L));
        SlotSharing.share(over, new ItemStack(Items.IRON_INGOT), 1);
        even("over the limit of one slot", over, BigInteger.valueOf(18_000_000_003L), 1);

        // Two kinds in 256 slots, by the sort for add-ons.
        List<BasicInventorySlot> mixed = slots(256, Items.STONE, MAX, 1);
        mixed.get(2).setStack(of(new ItemStack(Items.DIRT), MAX));
        mixed.get(3).setStack(of(new ItemStack(Items.DIRT), 2));
        check("256 slots, two kinds: sorted", true, AddonFactories.sort(mixed));
        for (Item item : new Item[]{Items.STONE, Items.DIRT}) {
            List<BasicInventorySlot> of = mixed.stream().filter(slot -> slot.getStack().is(item)).toList();
            check("256 slots, two kinds: " + item, sum(MAX, item == Items.STONE ? 1 : 2), SlotSharing.total(of));
        }
    }

    /** The largest factory of every kind there is, with more than a long in it. */
    static void factories(ServerLevel level, BlockPos pos) {
        int large = 0;
        int sorting = 0;
        for (var entry : ForgeRegistries.BLOCKS.getEntries()) {
            String id = entry.getKey().location().toString();
            if (!id.endsWith("factory") || !(entry.getValue() instanceof EntityBlock)) {
                continue;
            }
            MachineTest.clear(level, pos);
            if (!(MachineTest.place(level, pos, id) instanceof TileEntityMekanism tile)) {
                continue;
            }
            List<BasicInventorySlot> inputs = new ArrayList<>();
            List<BasicInventorySlot> outputs = new ArrayList<>();
            for (var slot : tile.getInventorySlots(null)) {
                if (slot instanceof InputInventorySlot input && input.isItemValid(new ItemStack(Items.STONE))) {
                    inputs.add(input);
                } else if (slot instanceof BasicInventorySlot basic && slot.getClass().getSimpleName().contains("Output")
                        || slot.getClass() == OutputInventorySlot.class) {
                    outputs.add((BasicInventorySlot) slot);
                }
            }
            if (inputs.size() < 3) {
                continue;
            }
            boolean allLong = inputs.stream().allMatch(MekanismSlots::isLong) && outputs.stream().allMatch(MekanismSlots::isLong);
            check(id + ": all " + inputs.size() + " inputs and " + outputs.size() + " outputs hold longs", true, allLong);
            inputs.get(0).setStack(of(new ItemStack(Items.STONE), MAX));
            inputs.get(1).setStack(of(new ItemStack(Items.STONE), 1));
            // Astral Mekanism's "astral" factories have no auto-sort.
            boolean sorts = AddonTest.sort(tile);
            AddonTest.tick(level, pos, tile, 3, false);
            check(id + ": more than a long, not one more or less", sum(MAX, 1), SlotSharing.total(inputs));
            if (sorts) {
                even(id + ": more than a long", inputs, sum(MAX, 1), 1);
                sorting++;
            }
            tile.load(tile.saveWithFullMetadata());
            check(id + ": more than a long, saved", sum(MAX, 1), SlotSharing.total(inputs));
            large = Math.max(large, inputs.size());
        }
        MachineTest.clear(level, pos);
        SelfTest.LOGGER.info("     largest factory: {} processes; {} kinds sort", large, sorting);
        if (net.minecraftforge.fml.ModList.get().isLoaded("astral_mekanism")) {
            check("astral_mekanism: a factory with 256 processes", 256, large);
        }
    }
}
