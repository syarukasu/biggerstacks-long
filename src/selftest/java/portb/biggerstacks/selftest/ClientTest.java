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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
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
        steps.addAll(List.of(this::fill, this::openInventory, this::synced, this::tooltip, this::hover, () -> shot("inventory"),
                () -> click(36 + 6, 0, ClickType.PICKUP), () -> same("take all"),
                () -> click(20, 1, ClickType.PICKUP), () -> click(21, 0, ClickType.PICKUP), () -> same("place"),
                () -> click(21, 0, ClickType.QUICK_MOVE), () -> same("shift click"),
                () -> minecraft.player.connection.sendCommand("biggerstacks quicksetup"), () -> type("2^62"), () -> shot("quicksetup"),
                () -> press("biggerstacks.save"), () -> { }, this::rulesChanged));
        if (ModList.get().isLoaded("stack64_taker")) {
            steps.addAll(List.of(this::openTaker, () -> type("2^40"), () -> shot("taker"), () -> type("2^"), () -> shot("taker_invalid"),
                    () -> type("2^40"), () -> press("\u00d72"), () -> check("Stack64 Taker x2", "" + (1L << 41), box().getValue()),
                    () -> press("screen.stack64_taker.amount.max"), () -> shot("taker_max"),
                    () -> type("2^33"), () -> press("screen.stack64_taker.amount.save"), this::hover, this::take, this::taken));
        }
        steps.add(() -> {
            LOGGER.info("CLIENT TEST done");
            minecraft.stop();
        });
    }

    void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || minecraft.player == null || --wait > 0) {
            return;
        }
        wait = 20;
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

    private void openTaker() {
        openInventory();
        try {
            Class.forName("dev.stack64taker.client.Stack64TakerAmountScreen").getMethod("open", Screen.class).invoke(null, minecraft.screen);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    private final AtomicLong before = new AtomicLong();

    private void take() {
        check("back in the inventory", true, minecraft.screen instanceof InventoryScreen);
        before.set(total(minecraft.player.inventoryMenu.getSlot(36 + 7).getItem()));
        InventoryScreen screen = (InventoryScreen) minecraft.screen;
        var slot = screen.getMenu().getSlot(36 + 7);
        double x = screen.getGuiLeft() + slot.x + 8;
        double y = screen.getGuiTop() + slot.y + 8;
        screen.render(new net.minecraft.client.gui.GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource()), (int) x, (int) y, 0);
        screen.mouseClicked(x, y, 3);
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
