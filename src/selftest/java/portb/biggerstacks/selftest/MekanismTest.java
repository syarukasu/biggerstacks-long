package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.lang.reflect.Field;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeGui;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.factory.TileEntityFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.items.IItemHandler;

/** A crusher and crushing factories: cobblestone to gravel. */
final class MekanismTest {
    private MekanismTest() {
    }

    private static final Item IN = Items.COBBLESTONE;
    private static final Item OUT = Items.GRAVEL;

    private static long content(TileEntityMekanism tile, Item item) {
        long sum = 0;
        for (IInventorySlot slot : tile.getInventorySlots(null)) {
            sum += slot.getStack().is(item) ? total(slot.getStack()) : 0;
        }
        return sum;
    }

    private static IInventorySlot slot(TileEntityMekanism tile, Class<?> type) {
        return tile.getInventorySlots(null).stream().filter(type::isInstance).findFirst().orElseThrow();
    }

    static void fill(BlockEntity machine, ItemStack stack) {
        slot((TileEntityMekanism) machine, InputInventorySlot.class).setStack(stack);
    }

    private static void work(ServerLevel level, BlockPos pos, TileEntityMekanism tile, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tile.getEnergyContainers(null).forEach(energy -> energy.setEnergy(energy.getMaxEnergy()));
            TileEntityMekanism.tickServer(level, pos, tile.getBlockState(), tile);
        }
    }

    private static AbstractContainerMenu menu(FakePlayer player, TileEntityMekanism tile) {
        return Attribute.get(tile.getBlockType(), AttributeGui.class).getProvider(tile).createMenu(33, player.getInventory(), player);
    }

    static void run(ServerLevel level, BlockPos pos, FakePlayer player) throws Exception {
        String id = "mekanism:crusher";
        TileEntityMekanism tile = (TileEntityMekanism) MachineTest.place(level, pos, id);
        slot(tile, InputInventorySlot.class).setStack(of(new ItemStack(IN), BIG));
        slot(tile, OutputInventorySlot.class).setStack(of(new ItemStack(OUT), W - 2));
        check(id + ": holds a long stack", BIG, content(tile, IN));
        work(level, pos, tile, 2001);
        long crushed = BIG - content(tile, IN);
        check(id + ": works past the window", true, crushed >= 9);
        check(id + ": one output for each input", W - 2 + crushed, content(tile, OUT));

        AbstractContainerMenu menu = menu(player, tile);
        TileEntityMekanism crusher = tile;
        Clicks.run(id + " input", player, menu, MachineTest.slotOf(menu, s -> s instanceof InventoryContainerSlot m && m.getInventorySlot() instanceof InputInventorySlot),
                IN, () -> content(crusher, IN), true);
        Clicks.run(id + " output", player, menu, MachineTest.slotOf(menu, s -> s instanceof InventoryContainerSlot m && m.getInventorySlot() instanceof OutputInventorySlot),
                OUT, () -> content(crusher, OUT), false);

        long before = content(tile, IN);
        for (Direction side : Direction.values()) {
            IItemHandler pipe = tile.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
            if (pipe != null && content(tile, IN) == before) {
                for (int i = 0; i < pipe.getSlots() && content(tile, IN) == before; i++) {
                    pipe.insertItem(i, new ItemStack(IN, 1000), false);
                }
            }
        }
        check(id + ": a pipe adds input", before + 1000, content(tile, IN));
        moveHouse(level, pos, player, tile, id, before + 1000);

        for (String factory : new String[]{"mekanism:basic_crushing_factory", "mekanism:ultimate_crushing_factory"}) {
            TileEntityFactory<?> machine = (TileEntityFactory<?>) MachineTest.place(level, pos, factory);
            List<IInventorySlot> inputs = field(machine, "inputSlots");
            List<IInventorySlot> outputs = field(machine, "outputSlots");
            inputs.get(0).setStack(of(new ItemStack(IN), BIG));
            Field sorting = TileEntityFactory.class.getDeclaredField("sorting");
            sorting.setAccessible(true);
            sorting.setBoolean(machine, true);
            work(level, pos, machine, 1);
            long smallest = inputs.stream().mapToLong(s -> total(s.getStack())).min().orElse(0);
            check(factory + ": sorted evenly", true, smallest >= BIG / inputs.size() - 1 - inputs.size());
            check(factory + ": sorting keeps the total", BIG, content(machine, IN));
            outputs.get(0).setStack(of(new ItemStack(OUT), W));
            work(level, pos, machine, 2001);
            long done = BIG - content(machine, IN);
            check(factory + ": every process works", true, done >= 9L * inputs.size());
            check(factory + ": one output for each input", W + done, content(machine, OUT));
            // Several stacks that fit an int each, but not together.
            for (IInventorySlot input : inputs) {
                input.setStack(new ItemStack(IN, (int) W - 5));
            }
            inputs.get(1).setStack(new ItemStack(IN, 7));
            long sum = content(machine, IN);
            work(level, pos, machine, 1);
            check(factory + ": sorts sums beyond an int", sum, content(machine, IN));
            inputs.get(2).setEmpty();
            inputs.get(0).setStack(of(new ItemStack(IN), BIG));
            inputs.get(1).setStack(of(new ItemStack(Items.SANDSTONE), BIG));
            long cobble = content(machine, IN);
            work(level, pos, machine, 1);
            check(factory + ": sorts two kinds, first", cobble, content(machine, IN));
            check(factory + ": sorts two kinds, second", BIG, content(machine, Items.SANDSTONE));
            moveHouse(level, pos, player, machine, factory, cobble);
        }
    }

    /** Every machine of Mekanism: whatever its input slots accept, they have to keep long stacks of it. */
    static void allMachines(ServerLevel level, BlockPos pos) {
        List<String> tested = new java.util.ArrayList<>();
        List<String> without = new java.util.ArrayList<>();
        List<Item> items = List.copyOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValues());
        for (var entry : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getEntries()) {
            String id = entry.getKey().location().toString();
            if (!id.startsWith("mekanism:") || !(entry.getValue() instanceof net.minecraft.world.level.block.EntityBlock)) {
                continue;
            }
            MachineTest.clear(level, pos);
            if (!(MachineTest.place(level, pos, id) instanceof TileEntityMekanism tile) || !tile.hasInventory()) {
                continue;
            }
            int slots = 0;
            boolean good = true;
            for (IInventorySlot slot : tile.getInventorySlots(null)) {
                if (!portb.biggerstacks.longstack.compat.MekanismSlots.isLong(slot)) {
                    continue;
                }
                Item item = items.stream().filter(i -> portb.biggerstacks.longstack.LongStacks.limit(new ItemStack(i)) == Long.MAX_VALUE)
                        .filter(i -> slot.insertItem(new ItemStack(i), Action.SIMULATE, AutomationType.INTERNAL).isEmpty()).findFirst().orElse(null);
                if (item == null) {
                    continue;
                }
                slots++;
                for (int n = 0; n < 3; n++) {
                    good &= slot.insertItem(new ItemStack(item, (int) W), Action.EXECUTE, AutomationType.INTERNAL).isEmpty();
                }
                good &= total(slot.getStack()) == 3 * W;
                good &= slot.extractItem((int) W, Action.EXECUTE, AutomationType.INTERNAL).getCount() == W;
                good &= slot.shrinkStack(5, Action.EXECUTE) == 5 && total(slot.getStack()) == 2 * W - 5;
                slot.deserializeNBT(slot.serializeNBT());
                good &= total(slot.getStack()) == 2 * W - 5;
            }
            if (slots > 0) {
                tested.add(id.substring(9) + " (" + slots + ")");
                check(id + ": keeps long stacks in " + slots + " slots", true, good);
            } else {
                without.add(id.substring(9));
            }
            tile.getInventorySlots(null).forEach(IInventorySlot::setEmpty);
        }
        SelfTest.LOGGER.info("     Mekanism, long: {}", tested);
        SelfTest.LOGGER.info("     Mekanism, no such slot: {}", without);
        MachineTest.clear(level, pos);
    }

    /** Machines at work: what they use and what comes out. */
    static void otherMachines(ServerLevel level, BlockPos pos) throws Exception {
        works(level, pos, "enrichment_chamber", "enriching", "minecraft:redstone", null, "mekanism:enriched_redstone", 1);
        works(level, pos, "energized_smelter", "smelting", "minecraft:raw_copper", null, "minecraft:copper_ingot", 1);
        works(level, pos, "precision_sawmill", "sawing", "minecraft:oak_log", null, "minecraft:oak_planks", 6);
        works(level, pos, "combiner", "combining", "minecraft:flint", "minecraft:cobblestone", "minecraft:gravel", 1);
    }

    private static Item item(String id) {
        return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
    }

    private static void works(ServerLevel level, BlockPos pos, String machine, String type, String in, String extra, String out, int each) throws Exception {
        for (String id : new String[]{"mekanism:" + machine, "mekanism:advanced_" + type + "_factory", "mekanism:ultimate_" + type + "_factory"}) {
            MachineTest.clear(level, pos);
            TileEntityMekanism tile = (TileEntityMekanism) MachineTest.place(level, pos, id);
            boolean factory = tile instanceof TileEntityFactory;
            if (factory) {
                Field sorting = TileEntityFactory.class.getDeclaredField("sorting");
                sorting.setAccessible(true);
                sorting.setBoolean(tile, true);
            }
            IInventorySlot output = slot(tile, OutputInventorySlot.class);
            output.setStack(of(new ItemStack(item(out)), W - 2));
            boolean filled = false;
            for (IInventorySlot slot : tile.getInventorySlots(null)) {
                if (!filled && slot instanceof InputInventorySlot && slot.isItemValid(new ItemStack(item(in)))
                        && slot.insertItem(new ItemStack(item(in)), Action.SIMULATE, AutomationType.INTERNAL).isEmpty()) {
                    slot.setStack(of(new ItemStack(item(in)), BIG));
                    filled = true;
                } else if (extra != null && slot instanceof InputInventorySlot && slot.isItemValid(new ItemStack(item(extra)))) {
                    slot.setStack(of(new ItemStack(item(extra)), BIG));
                }
            }
            work(level, pos, tile, 2001);
            long used = BIG - content(tile, item(in));
            check(id + ": works", true, used >= 9);
            check(id + ": output for its input", W - 2 + used * each, content(tile, item(out)));
            if (extra != null) {
                check(id + ": uses the second input", used, BIG - content(tile, item(extra)));
            }
        }
        MachineTest.clear(level, pos);
    }

    @SuppressWarnings("unchecked")
    private static List<IInventorySlot> field(TileEntityFactory<?> machine, String name) throws ReflectiveOperationException {
        Field field = TileEntityFactory.class.getDeclaredField(name);
        field.setAccessible(true);
        return (List<IInventorySlot>) field.get(machine);
    }

    /** Saves and loads the machine, breaks it and places the dropped item again. */
    private static void moveHouse(ServerLevel level, BlockPos pos, FakePlayer player, TileEntityMekanism tile, String id, long expected) {
        tile.load(tile.saveWithFullMetadata());
        check(id + ": saved", expected, content(tile, IN));
        Block block = tile.getBlockState().getBlock();
        ItemStack item = MachineTest.blockDrop(level, pos, block);
        check(id + ": drops itself", false, item.isEmpty());
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        ((BlockItem) item.getItem()).place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        player.getInventory().clearContent();
        check(id + ": placed again with its content", expected, level.getBlockEntity(pos) instanceof TileEntityMekanism placed ? content(placed, IN) : -1L);
        MachineTest.clear(level, pos);
    }
}
