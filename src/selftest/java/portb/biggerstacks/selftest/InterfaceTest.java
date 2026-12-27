package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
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
    private final AEKey chemical = chemical();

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
        craftingTerminal();
        alone("ae2:interface");
        if (net.minecraftforge.fml.ModList.get().isLoaded("megacells")) {
            alone("megacells:mega_interface");
        }
        if (chemical != null) {
            chemicalAlone();
        }

        // For later: an interface with power and a network.
        logic = ((InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface")).getInterfaceLogic();
        MachineTest.place(level, pos.east(), "ae2:creative_energy_cell");
        network.items.add(ITEM, 3 * BIG);
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
    }

    private void alone(String id) throws Exception {
        InterfaceBlockEntity be = (InterfaceBlockEntity) MachineTest.place(level, pos, id);
        logic = be.getInterfaceLogic();
        IItemHandler pipe = be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        for (int i = 0; i < 4; i++) {
            check(id + ": a pipe pushes a window", true, pipe.insertItem(0, new ItemStack(Items.COBBLESTONE, (int) W), false).isEmpty());
        }
        check(id + ": in one slot", 4 * W, logic.getStorage().getAmount(0));
        check(id + ": a pipe sees a window", W, total(pipe.getStackInSlot(0)));
        InterfaceMenu menu = new InterfaceMenu(InterfaceMenu.TYPE, 41, player.getInventory(), be);
        int slot = MachineTest.slotOf(menu, s -> Ae2Slots.isStorage(s) && s instanceof AppEngSlot && s.hasItem());
        Clicks.run(id, player, menu, slot, Items.COBBLESTONE, this::stored, true);

        logic.getConfig().setStack(3, new GenericStack(ITEM, 10));
        SetStockAmountMenu amount = new SetStockAmountMenu(42, player.getInventory(), be);
        amount.setLocator(MenuLocators.forBlockEntity(be));
        Method what = SetStockAmountMenu.class.getDeclaredMethod("setWhatToStock", int.class, appeng.api.stacks.AEKey.class, int.class);
        what.setAccessible(true);
        what.invoke(amount, 3, ITEM, 10);
        check(id + ": amount shown", 10L, ((LongStockMenu) amount).biggerstacks$getInitialAmount());
        check(id + ": largest amount", Long.MAX_VALUE, ((LongStockMenu) amount).biggerstacks$getMaxAmount());
        ((LongStockMenu) amount).biggerstacks$confirm(BIG);
        check(id + ": long amount set", BIG, logic.getConfig().getAmount(3));
        logic.getConfig().clear();

        var saved = be.saveWithFullMetadata();
        be.load(saved);
        check(id + ": saved", 4 * W, stored());
        level.destroyBlock(pos, true);
        check(id + ": broken", 4 * W, MachineTest.dropped(level, pos, Items.COBBLESTONE));
    }

    /** A shift click on the output of a crafting terminal, which looks through the network for every craft. */
    private void craftingTerminal() {
        Ae2Test.Storage storage = new Ae2Test.Storage();
        AEItemKey log = AEItemKey.of(Items.OAK_LOG);
        storage.items.add(log, BIG);
        var grid = new appeng.util.inv.AppEngInternalInventory(9);
        grid.setItemDirect(0, new ItemStack(Items.OAK_LOG));
        var terminal = (appeng.helpers.IMenuCraftingPacket) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{appeng.helpers.IMenuCraftingPacket.class},
                (proxy, method, arguments) -> method.getReturnType() == boolean.class ? (Object) false : method.getName().equals("getViewCells") ? java.util.List.of() : null);
        var slot = new appeng.menu.slot.CraftingTermSlot(player, appeng.api.networking.security.IActionSource.ofPlayer(player), (amount, mode, multiplier) -> amount,
                storage, grid, grid, terminal);
        InterfaceMenu menu = new InterfaceMenu(InterfaceMenu.TYPE, 44, player.getInventory(), (InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface"));
        slot.setMenu(menu);
        slot.set(new ItemStack(Items.OAK_PLANKS, 4));
        player.getInventory().clearContent();
        long start = System.nanoTime();
        slot.doClick(appeng.helpers.InventoryAction.CRAFT_SHIFT, player);
        long ms = (System.nanoTime() - start) / 1_000_000;
        check("crafting terminal: shift click makes", 1024L, Clicks.held(player, Items.OAK_PLANKS));
        check("crafting terminal: and uses", BIG - 256, storage.items.get(log));
        check("crafting terminal: takes no time (" + ms + " ms)", true, ms < 3000);
        player.getInventory().clearContent();
        level.removeBlock(pos, false);
    }

    interface MenuTest {
        void run(net.minecraft.world.inventory.AbstractContainerMenu menu) throws Exception;
    }

    /** An interface with a long stack in it, for mods that sort its slots. */
    static void sorting(ServerLevel level, BlockPos pos, FakePlayer player, MenuTest test) throws Exception {
        MachineTest.clear(level, pos);
        InterfaceBlockEntity be = (InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface");
        be.getInterfaceLogic().getStorage().setStack(2, new GenericStack(AEItemKey.of(Items.STONE), BIG));
        be.getInterfaceLogic().getStorage().setStack(4, new GenericStack(AEItemKey.of(Items.STONE), W));
        test.run(new InterfaceMenu(InterfaceMenu.TYPE, 75, player.getInventory(), be));
        be.getInterfaceLogic().getStorage().clear();
        MachineTest.clear(level, pos);
    }

    void connect() {
        var node = logic.getActionableNode();
        check("ae2:interface: has power", true, node != null && node.isPowered());
        node.getGrid().getStorageService().addGlobalStorageProvider(mounts -> mounts.mount(network));
        logic.getConfig().setStack(0, new GenericStack(ITEM, 5 * W + 3));
        if (chemical != null) {
            network.items.add(chemical, BIG);
            logic.getConfig().setStack(5, new GenericStack(chemical, 1234));
        }
    }

    void stocked() {
        check("ae2:interface: stocked from the network", 5 * W + 3, logic.getStorage().getAmount(0));
        check("ae2:interface: stocking keeps the total", 3 * BIG, network.items.get(ITEM) + stored());
        if (chemical != null) {
            check("appmek: chemical stocked", 1234L, logic.getStorage().getAmount(5));
            check("appmek: chemical left in the network", BIG - 1234, network.items.get(chemical));
        }
        logic.getConfig().clear();
    }

    /** Applied Mekanistics' chemicals are no items: their amounts and slots have to stay as AE2 makes them. */
    private void chemicalAlone() {
        InterfaceBlockEntity be = (InterfaceBlockEntity) MachineTest.place(level, pos, "ae2:interface");
        logic = be.getInterfaceLogic();
        long capacity = logic.getStorage().getCapacity(chemical.getType());
        check("appmek: capacity of a slot", capacity, logic.getStorage().getMaxAmount(chemical));
        check("appmek: takes as much", capacity, logic.getStorage().insert(0, chemical, BIG, appeng.api.config.Actionable.MODULATE));
        InterfaceMenu menu = new InterfaceMenu(InterfaceMenu.TYPE, 43, player.getInventory(), be);
        int slot = MachineTest.slotOf(menu, s -> Ae2Slots.isStorage(s) && s.hasItem());
        GenericStack shown = GenericStack.unwrapItemStack(menu.getSlot(slot).getItem());
        check("appmek: shown in the menu", new GenericStack(chemical, capacity), shown);
        player.containerMenu = menu;
        for (net.minecraft.world.inventory.ClickType type : new net.minecraft.world.inventory.ClickType[]{
                net.minecraft.world.inventory.ClickType.PICKUP, net.minecraft.world.inventory.ClickType.QUICK_MOVE, net.minecraft.world.inventory.ClickType.SWAP}) {
            menu.clicked(slot, 0, type, player);
        }
        check("appmek: clicks leave it alone", capacity, logic.getStorage().getAmount(0));
        check("appmek: and give nothing", true, player.getInventory().isEmpty() && menu.getCarried().isEmpty());
        be.load(be.saveWithFullMetadata());
        check("appmek: saved", capacity, logic.getStorage().getAmount(0));
        logic.getStorage().clear();
        level.removeBlock(pos, false);
    }

    private static AEKey chemical() {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("appmek")) {
            return null;
        }
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("#c", "appmek:chemical");
        tag.putString("gasName", "mekanism:hydrogen");
        tag.putLong("amount", 1);
        tag.putByte("t", (byte) 0);
        AEKey key = AEKey.fromTagGeneric(tag);
        check("appmek: hydrogen", true, key != null);
        return key;
    }

    void emptied() {
        if (chemical != null) {
            check("appmek: chemical given back", BIG, network.items.get(chemical));
        }
        check("ae2:interface: gave all back", 3 * BIG, network.items.get(ITEM));
        check("ae2:interface: is empty", 0L, stored());
        level.removeBlock(pos.east(), false);
        level.removeBlock(pos, false);
    }
}
