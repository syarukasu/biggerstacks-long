package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.LOGGER;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;

/** Every sorting mod that is installed, from its own button or packet to what is left in the chest. */
final class SorterMods {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final long W = 1073741823L;

    /** @param sort gets whether to sort the player's items */
    private record Sorter(String mod, boolean sortsPlayer, Action sort) {
    }

    private interface Action {
        void sort(boolean player) throws Exception;
    }

    private static final List<Sorter> SORTERS = List.of(
            new Sorter("invtweaks", true, player -> call(type("invtweaks.events.ClientEvents"), "requestSort", player, screen().getClass().getName())),
            new Sorter("quark", true, player -> call(field("org.violetmoon.quark.base.QuarkClient", "ZETA_CLIENT"), "sendToServer",
                    make("org.violetmoon.quark.base.network.message.SortInventoryMessage", player))),
            new Sorter("inventorysorter", true, player -> call(field("cpw.mods.inventorysorter.Network", "channel"), "sendToServer",
                    make("cpw.mods.inventorysorter.Network$ActionMessage", field("cpw.mods.inventorysorter.Action", "SORT"), player ? 30 : 0))),
            new Sorter("inventory_sort", true, player -> call(field("com.wzz.inventory_sort.InventorySortMod", "NETWORK"), "sendToServer",
                    make("com.wzz.inventory_sort.network.SortPacket", false, -1, player))),
            new Sorter("betterchest", false, player -> call(type("com.betterchest.network.ModNetwork"), "sendToServer",
                    make("com.betterchest.network.ServerboundSortPacket", field("com.betterchest.sort.SortType", "NAME")))),
            new Sorter("sophisticatedsorter", true, player -> call(field("com.sighs.sophisticatedsorter.network.NetworkHandler", "CHANNEL"), "sendToServer",
                    make("com.sighs.sophisticatedsorter.network.ServerSortPacket", "name", player ? "inventory" : "container", false))),
            new Sorter("stackforged", true, player -> call(field("com.roockydev.stackforged.network.PacketHandler", "INSTANCE"), "sendToServer",
                    make("com.roockydev.stackforged.network.PacketRequestSort", true))),
            new Sorter("sort_it_out", true, player -> {
                Class<?> packet = type("io.github.jamalam360.sort_it_out.network.C2SRequestSortPacket");
                call(type("io.github.jamalam360.sort_it_out.util.NetworkManager2"), "sendToServer",
                        make(packet.getName(), screen().getMenu().containerId, player ? 30 : 0), field(packet.getName(), "STREAM_CODEC"));
            }),
            new Sorter("clientsort", true, player -> call(type("dev.terminalmc.clientsort.client.inventory.operator.SingleUseOperator"), "sort",
                    screen(), screen().getMenu().getSlot(player ? 30 : 0), true, field("dev.terminalmc.clientsort.client.order.SortOrder", "ALPHABET"))),
            new Sorter("inventoryprofilesnext", false, player -> call(field("org.anti_ad.mc.ipnext.inventory.GeneralInventoryActions", "INSTANCE"), "doSort",
                    screen().getMenu(), false)),
            new Sorter("inventoryessentials", true, player -> {
                Class<?> clicker = type("net.blay09.mods.inventoryessentials.client.ClientInventorySorting$SlotClicker");
                Object clicks = java.lang.reflect.Proxy.newProxyInstance(clicker.getClassLoader(), new Class<?>[]{clicker}, (proxy, method, args) -> {
                    int button = 0;
                    Slot slot = null;
                    var kind = net.minecraft.world.inventory.ClickType.PICKUP;
                    for (Object arg : args) {
                        slot = arg instanceof Slot s ? s : slot;
                        button = arg instanceof Integer i ? i : button;
                        kind = arg instanceof net.minecraft.world.inventory.ClickType k ? k : kind;
                    }
                    MC.gameMode.handleInventoryMouseClick(screen().getMenu().containerId, slot.index, button, kind, MC.player);
                    return null;
                });
                call(type("net.blay09.mods.inventoryessentials.client.ClientInventorySorting"), "sort", screen(), screen().getMenu().getSlot(player ? 30 : 0), clicks);
            }),
            new Sorter("zeioinvsort", true, player -> call(type("com.zeio.invsort.InventorySorter"), "sort", screen().getMenu(), player)),
            new Sorter("sortchest", false, player -> call(type("net.itamio.sortchest.SortChestMod"), "sortContainer", screen())),
            new Sorter("inventorysort", true, player -> call(type("tempeststudios.inventorysort.sort.client.InventorySorter"), player ? "sortPlayerInventory" : "sortInventory", screen(), MC.player)),
            new Sorter("flowsort", true, player -> call(make("dev.flowsort.sort.InventoryAutoSorter", call(type("dev.flowsort.FlowSort"), "getConfig")),
                    player ? "sortVisiblePlayerInventory" : "sortOpenContainer", MC)),
            new Sorter("tidyslots", true, player -> {
                List<Slot> slots = new ArrayList<>(screen().getMenu().slots.subList(player ? 27 : 0, player ? 54 : 27));
                call(type("com.levls.tidyslots.Sorter"), "start", MC, slots, slots);
            }),
            new Sorter("simplesorter", false, player -> call(type("simplesorter.mc.InventoryScanner"), "requestSort")),
            new Sorter("nemos_inventory_sorting", false, player -> {
                int pressed = 0;
                for (var child : List.copyOf(screen().children())) {
                    if (child instanceof AbstractWidget button && button.getClass().getName().contains("nemos") && button.getClass().getSimpleName().startsWith("SortButton")) {
                        button.mouseClicked(button.getX() + 2, button.getY() + 2, 0);
                        pressed++;
                    }
                }
                check("nemos: buttons", true, pressed > 0);
            }));

    private SorterMods() {
    }

    static List<Runnable> steps(Consumer<Consumer<ServerPlayer>> onServer, java.util.function.Supplier<ServerPlayer> server, Consumer<String> sameMenu) {
        List<Runnable> steps = new ArrayList<>();
        for (Sorter sorter : SORTERS) {
            if (!ModList.get().isLoaded(sorter.mod)) {
                continue;
            }
            for (int run = 0; run < (sorter.sortsPlayer ? 4 : 2); run++) {
                boolean player = run >= 2;
                boolean again = run % 2 == 1;
                String name = "sorting mod " + sorter.mod + (player ? ", inventory" : ", chest") + (again ? " again" : "");
                String[] before = new String[2];
                if (!again) {
                    steps.add(() -> onServer.accept(p -> ScreenSetup.placeBlock(p, "minecraft:chest")));
                    steps.add(() -> onServer.accept(SorterMods::fill));
                    steps.add(() -> onServer.accept(ScreenSetup::openBlock));
                    steps.add(() -> { });
                }
                steps.add(() -> {
                    before[0] = all(server.get());
                    before[1] = places(server.get());
                    try {
                        sorter.sort.sort(player);
                    } catch (Exception problem) {
                        LOGGER.error("FAIL " + name, problem);
                    }
                });
                int wait = sorter.mod.equals("tidyslots") || sorter.mod.equals("simplesorter") || sorter.mod.equals("nemos_inventory_sorting") ? 6 : 3;
                for (int i = 0; i < wait; i++) {
                    steps.add(() -> { });
                }
                steps.add(() -> {
                    check(name, before[0], all(server.get()));
                    if (!again && !player) {
                        check(name + ": did something", true, !before[1].equals(places(server.get())));
                    }
                    LOGGER.info(name + " -> " + places(server.get()));
                    sameMenu.accept(name);
                });
            }
        }
        return steps;
    }

    private static void fill(ServerPlayer player) {
        Container chest = (Container) player.level().getBlockEntity(player.blockPosition().above(2));
        chest.clearContent();
        Object[][] items = {{3, Items.DIRT, 10_000_000_000_003L}, {4, Items.DIRT, W}, {5, Items.DIRT, W}, {6, Items.DIRT, W}, {10, Items.COBBLESTONE, 5_000_000_000_000L},
                {12, Items.COBBLESTONE, W}, {15, Items.IRON_INGOT, 40L}, {16, Items.SAND, W}, {17, Items.SAND, W}, {18, Items.SAND, W}, {20, Items.COBBLESTONE, 3L}, {22, Items.IRON_SWORD, 1L}};
        for (Object[] entry : items) {
            chest.setItem((int) entry[0], of(new ItemStack((Item) entry[1]), (long) entry[2]));
        }
        var inventory = player.getInventory();
        inventory.clearContent();
        Object[][] own = {{9, Items.STONE, 7_000_000_000_000L}, {15, Items.STONE, W}, {16, Items.STONE, W}, {17, Items.STONE, W}, {20, Items.DIRT, 4_000_000_000_000L}, {30, Items.SAND, 12L},
                {33, Items.DIAMOND_PICKAXE, 1L}};
        for (Object[] entry : own) {
            inventory.setItem((int) entry[0], of(new ItemStack((Item) entry[1]), (long) entry[2]));
        }
    }

    private static String all(ServerPlayer player) {
        TreeMap<String, BigInteger> all = new TreeMap<>();
        for (Slot slot : player.containerMenu.slots) {
            add(all, slot.getItem());
        }
        add(all, player.containerMenu.getCarried());
        for (var item : player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8))) {
            add(all, item.getItem());
        }
        return player.containerMenu.slots.size() + " slots, " + all;
    }

    private static void add(TreeMap<String, BigInteger> all, ItemStack stack) {
        if (!stack.isEmpty()) {
            all.merge(stack.getItem().toString(), BigInteger.valueOf(total(stack)), BigInteger::add);
        }
    }

    private static String places(ServerPlayer player) {
        StringBuilder places = new StringBuilder();
        for (Slot slot : player.containerMenu.slots) {
            if (slot.hasItem()) {
                places.append(slot.index).append(':').append(slot.getItem().getItem()).append('x').append(total(slot.getItem())).append(' ');
            }
        }
        return places.toString();
    }

    private static AbstractContainerScreen<?> screen() {
        return (AbstractContainerScreen<?>) MC.screen;
    }

    private static Class<?> type(String name) throws Exception {
        return Class.forName(name);
    }

    private static Object field(String owner, String name) throws Exception {
        Field field = type(owner).getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static boolean fits(Class<?>[] types, Object[] args) {
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < args.length; i++) {
            Class<?> wanted = types[i] == boolean.class ? Boolean.class : types[i] == int.class ? Integer.class : types[i];
            if (args[i] != null && !wanted.isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }

    private static Object make(String name, Object... args) throws Exception {
        for (Constructor<?> constructor : type(name).getDeclaredConstructors()) {
            if (fits(constructor.getParameterTypes(), args)) {
                constructor.setAccessible(true);
                return constructor.newInstance(args);
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Object call(Object target, String name, Object... args) throws Exception {
        for (Class<?> type = target instanceof Class<?> c ? c : target.getClass(); type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.getName().equals(name) && fits(method.getParameterTypes(), args)) {
                    method.setAccessible(true);
                    return method.invoke(target instanceof Class<?> ? null : target, args);
                }
            }
        }
        throw new NoSuchMethodException(target + " " + name);
    }
}
