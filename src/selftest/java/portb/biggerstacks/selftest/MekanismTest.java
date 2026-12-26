package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.lang.reflect.Field;
import java.util.List;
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
