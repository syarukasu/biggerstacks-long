package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.LOGGER;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.total;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import java.lang.reflect.Field;
import java.util.concurrent.Future;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;

/**
 * Autocrafting of more items than an int holds: a pattern provider pushes the cobblestone into a crusher, and the test
 * plays the crusher, as a real one would take years.
 */
final class CraftTest {
    private static final AEItemKey IN = AEItemKey.of(Items.COBBLESTONE);
    private static final AEItemKey OUT = AEItemKey.of(Items.GRAVEL);
    private static final long STOCK = 20_000_000_000L;
    private static final long PER_CRAFT = 10_000_000L;
    private static final long ORDER = 5_000_000_000L;

    private final ServerLevel level;
    private final BlockPos pos;
    private final Ae2Test.Storage network = new Ae2Test.Storage();
    private PatternProviderBlockEntity provider;
    private IInventorySlot input;
    private Future<ICraftingPlan> planning;
    private ICraftingPlan plan;

    CraftTest(ServerLevel level) {
        this.level = level;
        this.pos = new BlockPos(level.getSharedSpawnPos().getX() - 8, 220, level.getSharedSpawnPos().getZ() + 16);
    }

    void build() {
        level.getChunkAt(pos);
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        TileEntityMekanism crusher = (TileEntityMekanism) MachineTest.place(level, pos, "mekanism:crusher");
        input = crusher.getInventorySlots(null).stream().filter(InputInventorySlot.class::isInstance).findFirst().orElseThrow();
        Direction open = null;
        for (Direction side : Direction.values()) {
            var pipe = crusher.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
            for (int i = 0; pipe != null && i < pipe.getSlots(); i++) {
                if (pipe.insertItem(i, new ItemStack(Items.COBBLESTONE), true).isEmpty()) {
                    open = side;
                }
            }
        }
        BlockPos at = pos.relative(open);
        provider = (PatternProviderBlockEntity) MachineTest.place(level, at, "ae2:pattern_provider");
        provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[]{new GenericStack(IN, PER_CRAFT)}, new GenericStack[]{new GenericStack(OUT, PER_CRAFT)}));
        BlockPos next = at.relative(open);
        MachineTest.place(level, next, "ae2:creative_energy_cell");
        for (int i = 1; i <= 8; i++) {
            MachineTest.place(level, next.relative(open, i), i <= 2 ? (net.minecraftforge.fml.ModList.get().isLoaded("insaneae") ? "insaneae:16p_crafting_storage" : "ae2:256k_crafting_storage") : "ae2:crafting_accelerator");
        }
        network.items.add(IN, STOCK);
    }

    private IGrid grid() {
        return provider.getMainNode().getGrid();
    }

    void order() {
        check("craft: network is up", true, grid() != null && provider.getMainNode().isPowered());
        grid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(network));
        IActionSource source = IActionSource.ofMachine(provider);
        planning = grid().getCraftingService().beginCraftingCalculation(level, () -> source, OUT, ORDER, CalculationStrategy.REPORT_MISSING_ITEMS);
    }

    void submit() throws Exception {
        check("craft: planned", true, planning.isDone());
        plan = planning.get();
        check("craft: nothing missing", true, plan.missingItems().isEmpty());
        // The order needs ten billion bytes, more than can be built here.
        for (ICraftingCPU cpu : grid().getCraftingService().getCpus()) {
            Field storage = CraftingCPUCluster.class.getDeclaredField("storage");
            storage.setAccessible(true);
            storage.setLong(cpu, 1L << 50);
        }
        var result = grid().getCraftingService().submitJob(plan, null, null, false, IActionSource.ofMachine(provider));
        check("craft: started", true, result.successful());
        LOGGER.info("     craft: {} {} bytes, cpus {}", result.errorCode(), plan.bytes(), grid().getCraftingService().getCpus().size());
    }

    void look() {
        long inMachine = total(input.getStack());
        LOGGER.info("     craft: {} in the machine, {} in the network", inMachine, network.items.get(IN));
        check("craft: all of it in one slot of the machine", ORDER, inMachine);
        check("craft: taken from the network", STOCK - ORDER, network.items.get(IN));
    }

    /** What a crusher does to its input, only at once. */
    void crush() {
        long amount = total(input.getStack());
        input.setEmpty();
        long taken = grid().getStorageService().getInventory().insert(OUT, amount, Actionable.MODULATE, IActionSource.ofMachine(provider));
        check("craft: the network takes the output", amount, taken);
    }

    void done() {
        check("craft: all of the order arrived", ORDER, network.items.get(OUT));
        check("craft: used as much as it made", STOCK - ORDER, network.items.get(IN));
        check("craft: no job left", true, grid().getCraftingService().getCpus().stream().noneMatch(ICraftingCPU::isBusy));
        LOGGER.info("     craft: ACO is {}", ModList.get().isLoaded("ae2_crafting_optimizer") ? "installed" : "not installed");
    }
}
