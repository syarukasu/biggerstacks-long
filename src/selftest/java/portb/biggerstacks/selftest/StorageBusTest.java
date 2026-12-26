package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.check;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.me.storage.ExternalStorageFacade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/** What a storage bus does with a chest or machine: long amounts in one step. */
final class StorageBusTest {
    private StorageBusTest() {
    }

    static void run(ServerLevel level, BlockPos pos) {
        test("a plain item handler", new ItemStackHandler(3), true);
        for (String id : new String[]{"minecraft:chest", "minecraft:barrel", "minecraft:shulker_box", "ironchest:diamond_chest", "minecraft:hopper"}) {
            if (ModList.get().isLoaded(id.substring(0, id.indexOf(':')))) {
                test(id, handler(level, pos, id), true);
            }
        }
        if (ModList.get().isLoaded("mekanism")) {
            test("mekanism:crusher", handler(level, pos, "mekanism:crusher"), false);
        }
        if (ModList.get().isLoaded("modularrouters")) {
            limited("modularrouters:modular_router", handler(level, pos, "modularrouters:modular_router"));
        }
        // An item with a limit of 5,000,000,000.
        ExternalStorageFacade bus = ExternalStorageFacade.of(handler(level, pos, "minecraft:chest"));
        AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
        check("storage bus: fills several slots", 12_000_000_000L, bus.insert(iron, 12_000_000_000L, Actionable.MODULATE, IActionSource.empty()));
        check("storage bus: up to the limit of each", 5_000_000_000L, SelfTest.total(handler(level, pos).getStackInSlot(1)));
        check("storage bus: the rest in the next", 2_000_000_000L, SelfTest.total(handler(level, pos).getStackInSlot(2)));
        check("storage bus: no more than fits", 27 * 5_000_000_000L - 12_000_000_000L, bus.insert(iron, BIG, Actionable.MODULATE, IActionSource.empty()));
        check("storage bus: all of it again", 27 * 5_000_000_000L, bus.extract(iron, BIG, Actionable.MODULATE, IActionSource.empty()));
        level.removeBlock(pos, false);
    }

    private static IItemHandler handler(ServerLevel level, BlockPos pos, String id) {
        level.removeBlock(pos, false);
        MachineTest.place(level, pos, id);
        return handler(level, pos);
    }

    private static IItemHandler handler(ServerLevel level, BlockPos pos) {
        var be = level.getBlockEntity(pos);
        for (Direction side : Direction.values()) {
            IItemHandler handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
            for (int i = 0; handler != null && i < handler.getSlots(); i++) {
                if (handler.insertItem(i, Items.COBBLESTONE.getDefaultInstance(), true).isEmpty()) {
                    return handler;
                }
            }
        }
        throw new IllegalStateException("takes nothing");
    }

    private static void test(String name, IItemHandler handler, boolean givesBack) {
        AEItemKey item = AEItemKey.of(Items.COBBLESTONE);
        ExternalStorageFacade bus = ExternalStorageFacade.of(handler);
        check("storage bus on " + name + ": would take", 3 * BIG, bus.insert(item, 3 * BIG, Actionable.SIMULATE, IActionSource.empty()));
        check("storage bus on " + name + ": takes", 3 * BIG, bus.insert(item, 3 * BIG, Actionable.MODULATE, IActionSource.empty()));
        check("storage bus on " + name + ": takes more", BIG, bus.insert(item, BIG, Actionable.MODULATE, IActionSource.empty()));
        KeyCounter seen = new KeyCounter();
        bus.getAvailableStacks(seen);
        check("storage bus on " + name + ": shows", 4 * BIG, seen.get(item));
        if (givesBack) {
            check("storage bus on " + name + ": would give", 2 * BIG, bus.extract(item, 2 * BIG, Actionable.SIMULATE, IActionSource.empty()));
            check("storage bus on " + name + ": gives", 2 * BIG, bus.extract(item, 2 * BIG, Actionable.MODULATE, IActionSource.empty()));
            check("storage bus on " + name + ": gives the rest", 2 * BIG, bus.extract(item, Long.MAX_VALUE, Actionable.MODULATE, IActionSource.empty()));
            check("storage bus on " + name + ": is empty", 0L, bus.extract(item, Long.MAX_VALUE, Actionable.MODULATE, IActionSource.empty()));
        }
    }

    private static void limited(String name, IItemHandler handler) {
        AEItemKey item = AEItemKey.of(Items.COBBLESTONE);
        ExternalStorageFacade bus = ExternalStorageFacade.of(handler);
        long taken = bus.insert(item, BIG, Actionable.MODULATE, IActionSource.empty());
        KeyCounter seen = new KeyCounter();
        bus.getAvailableStacks(seen);
        check("storage bus on " + name + ": takes what it can keep", taken, seen.get(item));
        check("storage bus on " + name + ": gives that back", taken, bus.extract(item, BIG, Actionable.MODULATE, IActionSource.empty()));
    }
}
