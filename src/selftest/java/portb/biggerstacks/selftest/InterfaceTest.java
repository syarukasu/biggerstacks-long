package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.helpers.InterfaceLogic;
import appeng.menu.implementations.InterfaceMenu;
import appeng.menu.locator.MenuLocators;
import appeng.menu.implementations.SetStockAmountMenu;
import appeng.menu.slot.AppEngSlot;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.items.IItemHandler;
import portb.biggerstacks.longstack.compat.Ae2Slots;
import portb.biggerstacks.longstack.compat.LongStockMenu;

/** An AE2 interface, first on its own and then stocked from a network that needs some real ticks to start. */
final class InterfaceTest {
    private static final AEItemKey ITEM = AEItemKey.of(Items.COBBLESTONE);
    private final ServerLevel level;
    private final BlockPos pos;
    private final FakePlayer player;
    private final Ae2Test.Storage network = new Ae2Test.Storage();
    private InterfaceLogic logic;

    InterfaceTest(ServerLevel level) {
        this.level = level;
        this.pos = new BlockPos(level.getSharedSpawnPos().getX() - 8, 200, level.getSharedSpawnPos().getZ());
        this.player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "interface"));
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
    }

    private long stored() {
        long sum = 0;
        for (int i = 0; i < logic.getStorage().size(); i++) {
            sum += ITEM.equals(logic.getStorage().getKey(i)) ? logic.getStorage().getAmount(i) : 0;
        }
        return sum;
    }

    void alone() throws Exception {
        InterfaceBlockEntity be = (InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface");
        logic = be.getInterfaceLogic();
        IItemHandler pipe = be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        for (int i = 0; i < 4; i++) {
            check("ae2:interface: a pipe pushes a window", true, pipe.insertItem(0, new ItemStack(Items.COBBLESTONE, (int) W), false).isEmpty());
        }
        check("ae2:interface: in one slot", 4 * W, logic.getStorage().getAmount(0));
        check("ae2:interface: a pipe sees a window", W, total(pipe.getStackInSlot(0)));
        InterfaceMenu menu = new InterfaceMenu(InterfaceMenu.TYPE, 41, player.getInventory(), be);
        int slot = MachineTest.slotOf(menu, s -> Ae2Slots.isStorage(s) && s instanceof AppEngSlot && s.hasItem());
        Clicks.run("ae2:interface", player, menu, slot, Items.COBBLESTONE, this::stored, true);

        logic.getConfig().setStack(3, new GenericStack(ITEM, 10));
        SetStockAmountMenu amount = new SetStockAmountMenu(42, player.getInventory(), be);
        amount.setLocator(MenuLocators.forBlockEntity(be));
        Method what = SetStockAmountMenu.class.getDeclaredMethod("setWhatToStock", int.class, appeng.api.stacks.AEKey.class, int.class);
        what.setAccessible(true);
        what.invoke(amount, 3, ITEM, 10);
        check("ae2:interface: amount shown", 10L, ((LongStockMenu) amount).biggerstacks$getInitialAmount());
        check("ae2:interface: largest amount", Long.MAX_VALUE, ((LongStockMenu) amount).biggerstacks$getMaxAmount());
        ((LongStockMenu) amount).biggerstacks$confirm(BIG);
        check("ae2:interface: long amount set", BIG, logic.getConfig().getAmount(3));
        logic.getConfig().clear();

        var saved = be.saveWithFullMetadata();
        be.load(saved);
        check("ae2:interface: saved", 4 * W, stored());
        level.destroyBlock(pos, true);
        check("ae2:interface: broken", 4 * W, MachineTest.dropped(level, pos, Items.COBBLESTONE));

        // For later: an interface with power and a network.
        logic = ((InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface")).getInterfaceLogic();
        MachineTest.place(level, pos.east(), "ae2:creative_energy_cell");
        network.items.add(ITEM, 3 * BIG);
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
    }

    void connect() {
        var node = logic.getActionableNode();
        check("ae2:interface: has power", true, node != null && node.isPowered());
        node.getGrid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(network));
        logic.getConfig().setStack(0, new GenericStack(ITEM, 5 * W + 3));
    }

    void stocked() {
        check("ae2:interface: stocked from the network", 5 * W + 3, logic.getStorage().getAmount(0));
        check("ae2:interface: stocking keeps the total", 3 * BIG, network.items.get(ITEM) + stored());
        logic.getConfig().clear();
    }

    void emptied() {
        check("ae2:interface: gave all back", 3 * BIG, network.items.get(ITEM));
        check("ae2:interface: is empty", 0L, stored());
        level.removeBlock(pos.east(), false);
        level.removeBlock(pos, false);
    }
}
