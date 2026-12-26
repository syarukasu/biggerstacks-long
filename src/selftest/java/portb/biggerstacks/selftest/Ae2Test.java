package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.dirt;
import static portb.biggerstacks.selftest.SelfTest.total;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.implementations.menuobjects.IPortableTerminal;
import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.IConfigManager;
import appeng.menu.ISubMenu;
import appeng.helpers.InventoryAction;
import appeng.menu.me.common.MEStorageMenu;
import appeng.util.ConfigManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

/** A real AE2 terminal menu on an in-memory network. */
final class Ae2Test {
    private Ae2Test() {
    }

    private static final class Storage implements MEStorage {
        final KeyCounter items = new KeyCounter();

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (mode == Actionable.MODULATE) {
                items.add(what, amount);
            }
            return amount;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            long taken = Math.min(amount, items.get(what));
            if (mode == Actionable.MODULATE) {
                items.remove(what, taken);
            }
            return taken;
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            out.addAll(items);
        }

        @Override
        public Component getDescription() {
            return Component.literal("self test");
        }
    }

    private static final class Host extends ItemMenuHost implements IPortableTerminal {
        private final Storage storage;
        private final IConfigManager config;

        Host(FakePlayer player, Storage storage, IConfigManager config) {
            super(player, null, new ItemStack(Items.STICK));
            this.storage = storage;
            this.config = config;
        }

        @Override
        public MEStorage getInventory() {
            return storage;
        }

        @Override
        public IConfigManager getConfigManager() {
            return config;
        }

        @Override
        public double extractAEPower(double amount, Actionable mode, PowerMultiplier multiplier) {
            return amount;
        }

        @Override
        public void returnToMainMenu(Player player, ISubMenu menu) {
        }

        @Override
        public ItemStack getMainMenuIcon() {
            return getItemStack();
        }
    }

    /** Hands out a charged portable cell with 5,000 cobblestone, few enough for its battery. */
    static void givePortableCell(ServerPlayer player) {
        ItemStack cell = AEItems.PORTABLE_ITEM_CELL64K.stack();
        ((IAEItemPowerStorage) cell.getItem()).injectAEPower(cell, 1_000_000, Actionable.MODULATE);
        StorageCells.getCellInventory(cell, null).insert(AEItemKey.of(Items.COBBLESTONE), 5_000, Actionable.MODULATE, IActionSource.empty());
        player.setItemInHand(InteractionHand.MAIN_HAND, cell);
    }

    static void run(FakePlayer player) throws Exception {
        Storage storage = new Storage();
        IConfigManager config = new ConfigManager(() -> { });
        config.registerSetting(appeng.api.config.Settings.SORT_BY, appeng.api.config.SortOrder.NAME);
        config.registerSetting(appeng.api.config.Settings.VIEW_MODE, appeng.api.config.ViewItems.ALL);
        config.registerSetting(appeng.api.config.Settings.TYPE_FILTER, appeng.api.config.TypeFilter.ALL);
        config.registerSetting(appeng.api.config.Settings.SORT_DIRECTION, appeng.api.config.SortDir.ASCENDING);
        IPortableTerminal terminal = new Host(player, storage, config);
        MEStorageMenu menu = new MEStorageMenu(MEStorageMenu.WIRELESS_TYPE, 9, player.getInventory(), terminal);
        player.containerMenu = menu;
        menu.broadcastChanges();
        check("AE2 terminal is powered", true, menu.isPowered());
        AEItemKey dirt = AEItemKey.of(Items.DIRT);

        menu.setCarried(dirt(BIG));
        menu.handleInteraction(-1, InventoryAction.PICKUP_OR_SET_DOWN);
        check("AE2 terminal stores the cursor", BIG, storage.items.get(dirt));
        check("AE2 cursor empty", true, menu.getCarried().isEmpty());
        menu.setCarried(dirt(BIG));
        menu.handleInteraction(-1, InventoryAction.SPLIT_OR_PLACE_SINGLE);
        check("AE2 right click stores one", BIG + 1, storage.items.get(dirt));
        check("AE2 cursor keeps the rest", BIG - 1, total(menu.getCarried()));

        int slot = 0;
        while (menu.getSlot(slot).container != player.getInventory() || !menu.getSlot(slot).getItem().isEmpty()) {
            slot++;
        }
        menu.clicked(slot, 0, ClickType.PICKUP, player);
        check("placed in the inventory", BIG - 1, total(menu.getSlot(slot).getItem()));
        menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
        check("AE2 shift click stores all", 2 * BIG, storage.items.get(dirt));
        check("AE2 slot empty", true, menu.getSlot(slot).getItem().isEmpty());

        if (ModList.get().isLoaded("stack64_taker")) {
            menu.broadcastChanges();
            long serial = 0;
            java.lang.reflect.Method bySerial = MEStorageMenu.class.getDeclaredMethod("getStackBySerial", long.class);
            bySerial.setAccessible(true);
            while (serial < 100 && !dirt.equals(bySerial.invoke(menu, serial))) {
                serial++;
            }
            SelfTest.invoke("TakeAmountAe2Packet", "takeAmountFromAe2", player, 9, serial, 1L << 40);
            check("Stack64 Taker takes 2^40 from AE2", 1L << 40, total(menu.getCarried()));
            check("AE2 has the rest", 2 * BIG - (1L << 40), storage.items.get(dirt));
            SelfTest.invoke("TakeAmountAe2Packet", "takeAmountFromAe2", player, 9, serial, Long.MAX_VALUE);
            check("and everything", 2 * BIG, total(menu.getCarried()));
        }
        player.getInventory().clearContent();
        menu.setCarried(ItemStack.EMPTY);
    }
}
