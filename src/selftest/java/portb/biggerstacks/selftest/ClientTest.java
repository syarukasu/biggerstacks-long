package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.LOGGER;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;
import portb.biggerstacks.Constants;
import portb.biggerstacks.longstack.LongStacks;

/** Joins a single player world, clicks through the inventory and the screens, and takes screenshots. */
final class ClientTest {

    private final Minecraft minecraft = Minecraft.getInstance();
    private final Queue<Runnable> steps = new ArrayDeque<>();
    private int wait = 60;

    ClientTest() {
        if (System.getProperty("biggerstacks.selftest.multiplayer") != null) {
            // The server fills the inventory, see SelfTest.
            steps.addAll(List.of(this::openInventory, this::synced,
                    () -> click(36 + 6, 0, ClickType.PICKUP), () -> click(20, 0, ClickType.PICKUP), () -> click(20, 1, ClickType.PICKUP),
                    () -> click(21, 0, ClickType.PICKUP), () -> { }, this::afterSplit, () -> click(21, 0, ClickType.QUICK_MOVE), () -> { },
                    this::afterMerge, minecraft::stop));
            return;
        }
        if (System.getProperty("biggerstacks.selftest.sorters") != null) {
            steps.add(this::openInventory);
            steps.addAll(SorterMods.steps(this::onServer, this::serverPlayer, this::sameMenu));
            steps.add(() -> minecraft.setScreen(null));
            steps.add(minecraft::stop);
            return;
        }
        if (System.getProperty("biggerstacks.selftest.ae2only") != null) {
            steps.addAll(List.of(this::fill, this::openInventory));
            creativeSteps();
            blockSteps();
            ae2Steps();
            steps.add(minecraft::stop);
            return;
        }
        steps.addAll(List.of(this::fill, this::openInventory, this::synced, this::tooltip, this::hover, () -> shot("inventory"),
                () -> guiScale(3), () -> shot("inventory_3"), () -> guiScale(4), () -> shot("inventory_4"), () -> guiScale(2),
                () -> click(36 + 6, 0, ClickType.PICKUP), () -> same("take all"),
                () -> click(20, 1, ClickType.PICKUP), () -> click(21, 0, ClickType.PICKUP), () -> same("place"),
                () -> click(21, 0, ClickType.QUICK_MOVE), () -> same("shift click"),
                () -> minecraft.player.connection.sendCommand("biggerstacks quicksetup"), () -> type("2^62"), () -> shot("quicksetup"),
                () -> press("biggerstacks.save"), () -> { }, this::rulesChanged));
        if (ModList.get().isLoaded("stack64_taker")) {
            steps.addAll(List.of(this::openTaker, () -> type("2^40"), () -> shot("taker"), () -> type("2^"), () -> shot("taker_invalid"),
                    () -> type("2^40"), () -> press("\u00d72"), () -> check("Stack64 Taker x2", "" + (1L << 41), box().getValue()),
                    () -> press("\u00d710"), () -> check("Stack64 Taker x10", "" + (10L << 41), box().getValue()),
                    () -> press("\u00f72"), () -> press("\u00f710"), () -> check("back by /2 and /10", "" + (1L << 40), box().getValue()),
                    () -> type("9223372036854775807"), () -> press("\u00d710"),
                    () -> check("x10 stops at the maximum", "9223372036854775807", box().getValue()),
                    () -> type("5"), () -> press("\u00f710"), () -> check("/10 stops at 1", "1", box().getValue()),
                    () -> press("screen.stack64_taker.amount.max"), () -> shot("taker_max"),
                    () -> type("2^33"), () -> press("screen.stack64_taker.amount.save"), this::hover, this::take, this::taken));
            holdSteps();
        }
        blockSteps();
        creativeSteps();
        steps.add(() -> {
            LOGGER.info("CLIENT TEST done");
            minecraft.stop();
        });
    }

    void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || minecraft.player == null || --wait > 0) {
            return;
        }
        wait = 10;
        Runnable step = steps.poll();
        if (step != null) {
            try {
                step.run();
            } catch (RuntimeException problem) {
                LOGGER.error("FAIL client step", problem);
            }
        }
    }

    private ServerPlayer serverPlayer() {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private void fill() {
        minecraft.getSingleplayerServer().execute(() -> {
            ServerPlayer player = serverPlayer();
            minecraft.getSingleplayerServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
            player.setGameMode(GameType.SURVIVAL);
            SelfTest.fillInventory(player);
        });
    }

    private void openInventory() {
        minecraft.setScreen(new InventoryScreen(minecraft.player));
    }

    private void synced() {
        for (int i = 0; i < SelfTest.ITEMS.length; i++) {
            check("client sees slot " + i, SelfTest.AMOUNTS[i], total(minecraft.player.getInventory().getItem(i)));
        }
    }

    private void tooltip() {
        String lines = minecraft.player.getInventory().getItem(4)
                .getTooltipLines(minecraft.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList().toString();
        check("tooltip has the exact count", true, lines.contains("5,430,000,000,000"));
    }

    private void afterSplit() {
        check("half in one slot", Long.MAX_VALUE / 2, total(minecraft.player.inventoryMenu.getSlot(20).getItem()));
        check("half in the other", Long.MAX_VALUE / 2 + 1, total(minecraft.player.inventoryMenu.getSlot(21).getItem()));
    }

    private void afterMerge() {
        check("empty after shift click", true, minecraft.player.inventoryMenu.getSlot(21).getItem().isEmpty());
        long sum = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = minecraft.player.getInventory().getItem(i);
            sum += stack.is(Items.DIAMOND) ? total(stack) : 0;
        }
        check("all diamonds still there", Long.MAX_VALUE, sum);
    }

    private void guiScale(int scale) {
        minecraft.options.guiScale().set(scale);
        minecraft.resizeDisplay();
    }

    private void hover() {
        InventoryScreen screen = (InventoryScreen) minecraft.screen;
        var slot = screen.getMenu().getSlot(36 + 6);
        double scale = minecraft.getWindow().getGuiScale();
        GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), (screen.getGuiLeft() + slot.x + 8) * scale, (screen.getGuiTop() + slot.y + 8) * scale);
    }

    private void click(int slot, int button, ClickType type) {
        InventoryMenu menu = minecraft.player.inventoryMenu;
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, type, minecraft.player);
    }

    private void same(String what) {
        InventoryMenu here = minecraft.player.inventoryMenu;
        InventoryMenu there = serverPlayer().inventoryMenu;
        StringBuilder client = new StringBuilder("cursor " + total(here.getCarried()));
        StringBuilder server = new StringBuilder("cursor " + total(there.getCarried()));
        for (int i = 0; i < here.slots.size(); i++) {
            if (here.getSlot(i).hasItem() || there.getSlot(i).hasItem()) {
                client.append(", ").append(i).append(": ").append(total(here.getSlot(i).getItem()));
                server.append(", ").append(i).append(": ").append(total(there.getSlot(i).getItem()));
            }
        }
        check("client and server after " + what, server.toString(), client.toString());
    }

    private EditBox box() {
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof EditBox box) {
                return box;
            }
        }
        throw new IllegalStateException("No text field in " + minecraft.screen);
    }

    private void type(String text) {
        box().setValue(text);
    }

    private void press(String key) {
        String label = net.minecraft.client.resources.language.I18n.get(key);
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof Button button && button.getMessage().getString().equals(label)) {
                button.onPress();
                return;
            }
        }
        throw new IllegalStateException("No button " + label);
    }

    private void rulesChanged() {
        check("limit set in the screen", 1L << 62, LongStacks.limit(new ItemStack(Items.DIRT)));
        try {
            LOGGER.info("rules file:\n{}", Files.readString(Constants.RULESET_FILE));
        } catch (java.io.IOException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private static final int COAL = 36 + 7;
    private static final int TAKE_BUTTON = 3;

    /** The take key of Stack64 Taker, held down: through the same methods GLFW calls. */
    private void holdSteps() {
        Runnable putBack = () -> click(COAL, 0, ClickType.PICKUP);
        Runnable press = () -> mouse(true);
        Runnable release = () -> mouse(false);
        steps.addAll(List.of(putBack, this::hoverCoal,
                press, release, () -> cursorHolds("a short press", 1L << 33), putBack,
                press, () -> scroll(1), () -> { }, () -> shot("hold_scroll"), () -> cursorHolds("nothing before the release", 0), release,
                () -> cursorHolds("scrolled up once", 1L << 34), putBack,
                press, () -> scroll(-3), release, () -> cursorHolds("scrolled down three times", 1L << 31), putBack,
                press, () -> shift(true), () -> scroll(1), () -> shift(false), release, () -> cursorHolds("Shift and scroll", 10L << 31), putBack,
                press, () -> typeKeys("5000"), () -> shot("hold_typed"), release, () -> cursorHolds("typed 5000", 5000), putBack,
                press, () -> typeKeys("2^20"), () -> shot("hold_power"), release, () -> cursorHolds("typed 2^20", 1L << 20), putBack,
                press, () -> typeKeys("2^"), release, () -> cursorHolds("unfinished 2^", 0),
                press, () -> scroll(1), () -> key(GLFW.GLFW_KEY_ESCAPE), release, () -> cursorHolds("Esc", 0),
                press, release, () -> cursorHolds("the amount is kept", 1L << 20), putBack, () -> { },
                () -> same("holding the take key"),
                press, () -> typeKeys("64"), release, () -> cursorHolds("64", 64),
                press, release, () -> cursorHolds("pressed again: 64 more", 128),
                () -> {
                    // Faster than the server answers.
                    for (int i = 0; i < 3; i++) {
                        mouse(true);
                        mouse(false);
                    }
                }, () -> cursorHolds("three quick presses more", 320),
                press, () -> shot("hold_add"), release, () -> cursorHolds("and one more", 384), putBack,
                press, () -> scroll(60), release, () -> cursorHolds("scrolled up to all there is", 1L << 40), putBack,
                press, () -> typeKeys("2^50"), () -> shot("hold_over"), release, () -> cursorHolds("typed more than there is", 1L << 40), putBack,
                press, () -> scroll(-1), release, () -> cursorHolds("one notch down from too much", 1L << 39), putBack,
                press, () -> scroll(-1), () -> button(1, true), () -> button(1, false), release, () -> cursorHolds("right click cancels", 0),
                () -> check("all coal is back", 1L << 40, total(minecraft.player.inventoryMenu.getSlot(COAL).getItem())),
                () -> hoverSlot(37), press, () -> scroll(-1), release, () -> cursorHolds("one notch down from 1500", 1024),
                () -> click(37, 0, ClickType.PICKUP), press, () -> shot("hold_first"), () -> { }, () -> { }, () -> { }, () -> shot("hold_help"),
                () -> key(GLFW.GLFW_KEY_ESCAPE), release, () -> same("all of it")));
        ae2Steps();
    }

    /** The screens of blocks that hold long stacks: what the client shows and what a click does there. */
    private void blockSteps() {
        if (ModList.get().isLoaded("ae2")) {
            steps.addAll(List.of(() -> onServer(ScreenSetup::placeInterface), () -> { }, () -> onServer(ScreenSetup::openInterface), () -> { }, () -> { }, () -> shot("interface"),
                    () -> sameMenu("interface"), () -> clickItem(Items.COBBLESTONE, 1, ClickType.PICKUP), () -> { }, () -> sameMenu("interface, half taken"),
                    () -> clickItem(Items.COBBLESTONE, 0, ClickType.PICKUP), () -> { }, () -> sameMenu("interface, put back"),
                    () -> onServer(ScreenSetup::openStockAmount), () -> { }, () -> { }, () -> shot("stock_before"), () -> type("5000000000000"), () -> shot("stock_amount"),
                    () -> pressFirst(), () -> { }, () -> onServer(player -> stockAmount.set(ScreenSetup.stockAmount(player))), () -> { },
                    () -> check("stock amount set in the screen", 5_000_000_000_000L, stockAmount.get())));
        }
        if (ModList.get().isLoaded("mekanism")) {
            steps.addAll(List.of(() -> onServer(player -> ScreenSetup.placeBlock(player, "mekanism:crusher")), () -> { }, () -> onServer(ScreenSetup::openBlock), () -> { }, () -> { }, () -> { }, () -> shot("crusher"), () -> hoverItem(Items.COBBLESTONE), () -> shot("tooltip"),
                    () -> check("the last line of a tooltip is the count", true, lastLine().contains("7,654,321,000,000")),
                    () -> sameMenu("crusher"), () -> clickItem(Items.COBBLESTONE, 0, ClickType.QUICK_MOVE), () -> { }, () -> sameMenu("crusher, shift click"),
                    () -> clickItem(Items.COBBLESTONE, 0, ClickType.QUICK_MOVE), () -> { }, () -> sameMenu("crusher, shift click back")));
        }
        steps.addAll(List.of(() -> onServer(player -> ScreenSetup.placeTable(player, "minecraft:crafting_table")), () -> { }, () -> onServer(ScreenSetup::openBlock), () -> { }, () -> { }, () -> { },
                () -> clickItem(Items.OAK_LOG, 0, ClickType.QUICK_MOVE), () -> { }, () -> shot("crafting_table"), () -> sameMenu("crafting table"),
                () -> clickItem(Items.OAK_PLANKS, 0, ClickType.QUICK_MOVE), () -> { }, () -> { }, () -> shot("crafting_table_done"), () -> sameMenu("crafting table, shift click")));
        steps.addAll(List.of(() -> onServer(player -> ScreenSetup.placeBlock(player, "minecraft:furnace")), () -> { }, () -> onServer(ScreenSetup::openBlock), () -> { }, () -> { }, () -> shot("furnace"),
                () -> sameMenu("furnace")));
        if (ModList.get().isLoaded("ironchest")) {
            steps.addAll(List.of(() -> onServer(player -> ScreenSetup.placeBlock(player, "ironchest:diamond_chest")), () -> { }, () -> onServer(ScreenSetup::openBlock), () -> { }, () -> { }, () -> shot("diamond_chest"),
                    () -> sameMenu("diamond chest")));
        }
    }

    /** What a player gets out of the creative inventory. */
    private void creativeSteps() {
        steps.addAll(List.of(() -> onServer(player -> {
            player.closeContainer();
            player.getInventory().clearContent();
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        }), () -> { }, () -> { }, () -> minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(minecraft.player, minecraft.player.connection.enabledFeatures(), false)), () -> { },
                () -> creativeClick(0, 0, ClickType.QUICK_MOVE), () -> check("creative: a full stack on the cursor", Long.MAX_VALUE, total(minecraft.player.containerMenu.getCarried())),
                () -> creativeClick(45, 0, ClickType.PICKUP), () -> creativeClick(1, 3, ClickType.SWAP), () -> { }, () -> { }, () -> shot("creative"),
                () -> check("creative: placed in the hotbar", Long.MAX_VALUE, total(serverPlayer().getInventory().getItem(0))),
                () -> check("creative: by number key", Long.MAX_VALUE, total(serverPlayer().getInventory().getItem(3))),
                () -> minecraft.setScreen(null), () -> { }, () -> shot("creative_hotbar"),
                () -> { }));
        middleClicks();
        steps.addAll(List.of(() -> onServer(player -> player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL)), () -> { }));
    }

    private long cursor() {
        return total(minecraft.player.containerMenu.getCarried());
    }

    private void middle(int index) {
        var screen = (AbstractContainerScreen<?>) minecraft.screen;
        hover(screen, screen.getMenu().getSlot(index));
    }

    /** Every way to a full stack with the middle button, with the mouse itself. */
    private void middleClicks() {
        Runnable down = () -> button(GLFW.GLFW_MOUSE_BUTTON_MIDDLE, true);
        Runnable up = () -> button(GLFW.GLFW_MOUSE_BUTTON_MIDDLE, false);
        steps.addAll(List.of(() -> minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(minecraft.player, minecraft.player.connection.enabledFeatures(), false)), () -> { },
                () -> middle(2), down, up, () -> check("middle click: list of items", Long.MAX_VALUE, cursor()), () -> minecraft.player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY),
                () -> minecraft.setScreen(null), () -> { },
                // A chest with three stones.
                () -> onServer(player -> {
                    ScreenSetup.placeBlock(player, "minecraft:chest");
                    ScreenSetup.few(player);
                }), () -> { }, () -> onServer(ScreenSetup::openBlock), () -> { }, () -> { }));
        if (ModList.get().isLoaded("invtweaks")) {
            // There the middle button sorts the chest.
            for (int i = 0; i < 3; i++) {
                String name = "middle click: Inventory Tweaks sorts the chest " + (i + 1);
                steps.addAll(List.of(() -> onServer(ScreenSetup::unsorted), () -> { }, () -> middle(10), down, up, () -> { }, () -> { }, () -> { },
                        () -> check(name, "one stack of 8000000000003", ScreenSetup.chest(serverPlayer())), () -> sameMenu(name)));
            }
        } else {
            chestClicks(down, up);
        }
        otherClicks(down, up);
    }

    private void chestClicks(Runnable down, Runnable up) {
        steps.addAll(List.of(() -> middle(0), down, up, () -> { },
                () -> check("middle click: chest", Long.MAX_VALUE, cursor()), () -> check("middle click: chest, server", Long.MAX_VALUE, total(serverPlayer().containerMenu.getCarried())),
                () -> middle(3), down, () -> middle(4), () -> middle(5), up, () -> { }, () -> { },
                () -> check("middle drag: first slot", Long.MAX_VALUE, total(serverPlayer().containerMenu.getSlot(4).getItem())),
                () -> check("middle drag: last slot", Long.MAX_VALUE, total(serverPlayer().containerMenu.getSlot(5).getItem())),
                () -> sameMenu("middle drag")));
    }

    private void otherClicks(Runnable down, Runnable up) {
        if (ModList.get().isLoaded("jei")) {
            steps.addAll(List.of(() -> check("middle click: JEI's stack", Long.MAX_VALUE, jeiStack()), () -> onServer(player -> {
                player.containerMenu.setCarried(new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 5));
                jeiPickup(player);
            }), () -> { }, () -> { }, () -> check("middle click: JEI, server", Long.MAX_VALUE, total(serverPlayer().containerMenu.getCarried())),
                    () -> check("middle click: JEI, client", Long.MAX_VALUE, cursor()), () -> onServer(player -> player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY)), () -> { }));
        }
        if (ModList.get().isLoaded("ae2")) {
            steps.addAll(List.of(this::giveCell, () -> { }, this::openCell, () -> { }, () -> { }, this::hoverRepoSlot, down, up, () -> { }, () -> { },
                    () -> check("middle click: ME terminal", Long.MAX_VALUE, cursor()),
                    () -> check("middle click: ME terminal, server", Long.MAX_VALUE, total(serverPlayer().containerMenu.getCarried())),
                    () -> onServer(player -> player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY)), () -> { }, () -> minecraft.setScreen(null), () -> { }));
        }
    }

    private static long jeiStack() {
        try {
            var copy = Class.forName("mezz.jei.gui.util.CommandUtil").getDeclaredMethod("copyWithSize", net.minecraft.world.item.ItemStack.class, int.class);
            copy.setAccessible(true);
            var one = new net.minecraft.world.item.ItemStack(Items.COBBLESTONE);
            return total((net.minecraft.world.item.ItemStack) copy.invoke(null, one, one.getMaxStackSize()));
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private static void jeiPickup(ServerPlayer player) {
        try {
            Class.forName("mezz.jei.common.util.ServerCommandUtil").getMethod("mousePickupItemStack", net.minecraft.world.entity.player.Player.class, net.minecraft.world.item.ItemStack.class)
                    .invoke(null, player, portb.biggerstacks.longstack.LongStacks.copyWithTotal(new net.minecraft.world.item.ItemStack(Items.COBBLESTONE), Long.MAX_VALUE));
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private void creativeClick(int index, int button, ClickType type) {
        var screen = (net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) minecraft.screen;
        try {
            // slotClicked
            net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class, "m_6597_",
                    Slot.class, int.class, int.class, ClickType.class).invoke(screen, screen.getMenu().getSlot(index), index, button, type);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private void onServer(java.util.function.Consumer<ServerPlayer> action) {
        minecraft.getSingleplayerServer().execute(() -> action.accept(serverPlayer()));
    }

    /** The first slot that is not the player's, or after it the player's, with this item. */
    private void clickItem(Item item, int button, ClickType type) {
        var menu = minecraft.player.containerMenu;
        for (Slot slot : menu.slots) {
            if (slot.getItem().is(item)) {
                minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slot.index, button, type, minecraft.player);
                return;
            }
        }
        throw new IllegalStateException("no " + item);
    }

    private void hoverItem(Item item) {
        var screen = (AbstractContainerScreen<?>) minecraft.screen;
        hover(screen, screen.getMenu().slots.stream().filter(slot -> slot.getItem().is(item)).findFirst().orElseThrow());
    }

    private String lastLine() {
        var stack = minecraft.player.containerMenu.slots.stream().map(Slot::getItem).filter(item -> item.is(Items.COBBLESTONE)).findFirst().orElseThrow();
        var lines = stack.getTooltipLines(minecraft.player, TooltipFlag.NORMAL);
        return lines.get(lines.size() - 1).getString();
    }

    private void pressFirst() {
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof Button button && button.getMessage().getString().equals(appeng.core.localization.GuiText.Set.text().getString())) {
                button.onPress();
                return;
            }
        }
        throw new IllegalStateException("no save button");
    }

    private void sameMenu(String what) {
        var here = minecraft.player.containerMenu;
        var there = serverPlayer().containerMenu;
        check(what + ": the menu is open", true, here.containerId == there.containerId && here.containerId != 0);
        StringBuilder client = new StringBuilder("cursor " + total(here.getCarried()));
        StringBuilder server = new StringBuilder("cursor " + total(there.getCarried()));
        for (int i = 0; i < there.slots.size(); i++) {
            if (there.getSlot(i).hasItem()) {
                server.append(", ").append(i).append(": ").append(total(there.getSlot(i).getItem()));
                client.append(", ").append(i).append(": ").append(total(here.getSlot(i).getItem()));
            }
        }
        check(what + ": client and server", server.toString(), client.toString());
    }

    private void ae2Steps() {
        Runnable press = () -> mouse(true);
        Runnable release = () -> mouse(false);
        if (ModList.get().isLoaded("ae2")) {
            steps.addAll(List.of(this::giveCell, () -> { }, this::openCell, () -> { }, () -> { }, this::hoverRepoSlot, press, () -> scroll(1), () -> shot("hold_ae2"), release, () -> { },
                    () -> check("take key in AE2: one notch up from 1024", 2048L, total(minecraft.player.containerMenu.getCarried())),
                    press, release, () -> { },
                    () -> check("take key in AE2: pressed again", 4096L, total(minecraft.player.containerMenu.getCarried())),
                    press, () -> scroll(60), () -> shot("hold_ae2_all"), release, () -> { },
                    () -> check("take key in AE2: all of it", 5_000L, total(minecraft.player.containerMenu.getCarried())),
                    () -> check("the server agrees", 5_000L, total(serverPlayer().containerMenu.getCarried()))));
        }
    }

    private void cursorHolds(String what, long amount) {
        check("take key: " + what, amount, total(minecraft.player.inventoryMenu.getCarried()));
        check("the inventory is still open", true, minecraft.screen instanceof InventoryScreen);
    }

    private void input(Object handler, String method, Class<?>[] types, Object... arguments) {
        try {
            net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod((Class<?>) handler.getClass(), method, types).invoke(handler, arguments);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private long window() {
        return minecraft.getWindow().getWindow();
    }

    private void giveCell() {
        minecraft.setScreen(null);
        minecraft.getSingleplayerServer().execute(() -> Ae2Test.givePortableCell(serverPlayer()));
    }

    private void openCell() {
        minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
    }

    private void hoverRepoSlot() {
        for (Slot slot : minecraft.player.containerMenu.slots) {
            if (slot.getClass().getSimpleName().equals("RepoSlot")) {
                hover((AbstractContainerScreen<?>) minecraft.screen, slot);
                return;
            }
        }
        throw new IllegalStateException("No terminal: " + minecraft.screen + ", server has " + serverPlayer().containerMenu
                + ", in hand " + serverPlayer().getMainHandItem() + ", sneaking " + serverPlayer().isShiftKeyDown());
    }

    private void hoverCoal() {
        hoverSlot(COAL);
    }

    private void hoverSlot(int index) {
        hover((InventoryScreen) minecraft.screen, minecraft.player.inventoryMenu.getSlot(index));
    }

    private void hover(AbstractContainerScreen<?> screen, Slot slot) {
        double scale = minecraft.getWindow().getGuiScale();
        input(minecraft.mouseHandler, "m_91561_", new Class<?>[]{long.class, double.class, double.class}, window(),
                (screen.getGuiLeft() + slot.x + 8) * scale, (screen.getGuiTop() + slot.y + 8) * scale);
    }

    private void mouse(boolean down) {
        button(TAKE_BUTTON, down);
    }

    private void button(int button, boolean down) {
        input(minecraft.mouseHandler, "m_91530_", new Class<?>[]{long.class, int.class, int.class, int.class}, window(), button, down ? 1 : 0, 0);
    }

    private void scroll(double delta) {
        input(minecraft.mouseHandler, "m_91526_", new Class<?>[]{long.class, double.class, double.class}, window(), 0.0, delta);
    }

    private void key(int key) {
        minecraft.keyboardHandler.keyPress(window(), key, 0, 1, 0);
        minecraft.keyboardHandler.keyPress(window(), key, 0, 0, 0);
    }

    private void typeKeys(String text) {
        for (char c : text.toCharArray()) {
            if (c != '^') {
                key(c); // GLFW's codes of the digit keys are their ASCII codes
            }
            input(minecraft.keyboardHandler, "m_90889_", new Class<?>[]{long.class, int.class, int.class}, window(), (int) c, 0);
        }
    }

    /** Shift is read from the window system, so it has to be a real key. */
    private void shift(boolean down) {
        try {
            new ProcessBuilder("xdotool", down ? "keydown" : "keyup", "shift").start().waitFor();
        } catch (java.io.IOException | InterruptedException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private void openTaker() {
        openInventory();
        try {
            Class.forName("dev.stack64taker.client.Stack64TakerAmountScreen").getMethod("open", Screen.class).invoke(null, minecraft.screen);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private final AtomicLong stockAmount = new AtomicLong();
    private final AtomicLong before = new AtomicLong();

    private void take() {
        check("back in the inventory", true, minecraft.screen instanceof InventoryScreen);
        before.set(total(minecraft.player.inventoryMenu.getSlot(36 + 7).getItem()));
        InventoryScreen screen = (InventoryScreen) minecraft.screen;
        var slot = screen.getMenu().getSlot(36 + 7);
        double x = screen.getGuiLeft() + slot.x + 8;
        double y = screen.getGuiTop() + slot.y + 8;
        screen.render(new net.minecraft.client.gui.GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource()), (int) x, (int) y, 0);
        screen.mouseClicked(x, y, TAKE_BUTTON);
        mouse(false);
    }

    private void taken() {
        same("Stack64 Taker");
        LOGGER.info("coal before {}, cursor now {}", before.get(), total(minecraft.player.inventoryMenu.getCarried()));
        check("Stack64 Taker took 2^33", 1L << 33, total(minecraft.player.inventoryMenu.getCarried()));
    }

    private void shot(String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(), message -> { });
    }
}
