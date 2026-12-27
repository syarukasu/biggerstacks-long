package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.MAX;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeGui;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import portb.biggerstacks.longstack.compat.SortingMods;

/** Middle click in a menu: Inventory Tweaks and the like. */
final class SortModsTest {
    private final ServerLevel level;
    private final BlockPos pos;
    private final FakePlayer player;
    private AbstractContainerMenu menu;

    private SortModsTest(ServerLevel level) {
        this.level = level;
        pos = new BlockPos(level.getSharedSpawnPos().getX() + 50, 200, level.getSharedSpawnPos().getZ());
        level.getChunkAt(pos);
        player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sorting"));
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
    }

    static void run(ServerLevel level) throws Exception {
        SortModsTest test = new SortModsTest(level);
        test.menus(false);
        if (ModList.get().isLoaded("invtweaks")) {
            test.menus(true);
        }
        if (ModList.get().isLoaded("sophisticatedcore")) {
            test.sophisticated();
        }
        MachineTest.clear(level, test.pos);
    }

    /** All items in the menu, with the player's, and what lies around. */
    private Map<String, BigInteger> all() {
        Map<String, BigInteger> all = new TreeMap<>();
        for (Slot slot : menu.slots) {
            if (slot.hasItem() && !(menu instanceof CraftingMenu && slot.index == 0)) {
                all.merge(slot.getItem().getItem().toString(), BigInteger.valueOf(total(slot.getItem())), BigInteger::add);
            }
        }
        return all;
    }

    private void sort(boolean withMod, boolean own) throws Exception {
        if (withMod) {
            Method sort = Class.forName("invtweaks.util.Sorting").getMethod("executeSort", net.minecraft.world.entity.player.Player.class, boolean.class, String.class);
            // The way it is called when its packet arrives.
            portb.biggerstacks.longstack.compat.SortGuard.run(player, true, () -> {
                try {
                    sort.invoke(null, player, own, "none");
                } catch (ReflectiveOperationException problem) {
                    throw new IllegalStateException(problem);
                }
            });
        } else if (!own) {
            SortingMods.sort(menu.slots.stream().filter(slot -> !(slot.container instanceof Inventory))
                            .filter(slot -> slot.mayPickup(player) && (!slot.hasItem() || slot.mayPlace(slot.getItem()))).toList(),
                    Comparator.comparing((ItemStack stack) -> ForgeRegistries.ITEMS.getKey(stack.getItem())));
        }
        CraftingTest.settle();
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
    }

    private void sorted(String name, boolean withMod, boolean own) throws Exception {
        Map<String, BigInteger> before = all();
        for (int i = 0; i < 3; i++) {
            sort(withMod, own);
            check((withMod ? "Inventory Tweaks, " : "sorting, ") + name + " " + (i + 1), before.toString(), all().toString());
        }
    }

    private void open(AbstractContainerMenu menu) {
        this.menu = menu;
        player.containerMenu = menu;
        player.getInventory().clearContent();
    }

    private void menus(boolean withMod) throws Exception {
        SimpleContainer chest = new SimpleContainer(27);
        open(ChestMenu.threeRows(71, player.getInventory(), chest));
        chest.setItem(3, of(new ItemStack(Items.STONE), BIG));
        chest.setItem(5, of(new ItemStack(Items.DIRT), 7 * W));
        chest.setItem(9, of(new ItemStack(Items.STONE), W));
        chest.setItem(20, new ItemStack(Items.STONE, 5));
        chest.setItem(21, new ItemStack(Items.IRON_SWORD));
        chest.setItem(22, new ItemStack(Items.IRON_SWORD));
        sorted("chest", withMod, false);
        check("one stack of each", 2L, java.util.stream.IntStream.range(0, 27).filter(i -> chest.getItem(i).is(Items.STONE) || chest.getItem(i).is(Items.DIRT)).count());
        chest.clearContent();
        for (int i = 0; i < 27; i++) {
            chest.setItem(i, of(new ItemStack(i % 2 == 0 ? Items.STONE : Items.DIRT), MAX - i));
        }
        sorted("chest full of full stacks", withMod, false);
        chest.clearContent();
        chest.setItem(0, of(new ItemStack(Items.IRON_INGOT), 8_000_000_000L));
        sorted("over the limit", withMod, false);

        if (withMod) {
            open(ChestMenu.threeRows(72, player.getInventory(), new SimpleContainer(27)));
            player.getInventory().setItem(4, of(new ItemStack(Items.STONE), BIG));
            player.getInventory().setItem(14, of(new ItemStack(Items.STONE), 3 * W));
            player.getInventory().setItem(30, of(new ItemStack(Items.DIRT), MAX));
            player.getInventory().setItem(31, of(new ItemStack(Items.DIRT), MAX));
            player.getInventory().setItem(32, of(new ItemStack(Items.IRON_INGOT), 8_000_000_000L));
            sorted("own inventory", true, true);
        }

        open(new CraftingMenu(73, player.getInventory(), ContainerLevelAccess.create(level, pos)));
        menu.getSlot(2).set(of(new ItemStack(Items.STONE), BIG));
        menu.getSlot(6).set(of(new ItemStack(Items.STONE), 2 * W));
        menu.getSlot(7).set(of(new ItemStack(Items.DIRT), 2 * W));
        sorted("crafting table", withMod, false);

        if (ModList.get().isLoaded("mekanism")) {
            for (String id : new String[]{"mekanism:crusher", "mekanism:combiner", "mekanism:ultimate_crushing_factory", "mekanism:personal_chest", "astral_mekanism:item_sortable_storage",
                    "mekanism_extras:absolute_crushing_factory"}) {
                machine(id, withMod);
            }
        }
        if (ModList.get().isLoaded("ae2")) {
            InterfaceTest.sorting(level, pos, player, test -> {
                open(test);
                sorted("ae2:interface", withMod, false);
            });
        }
    }

    private void machine(String id, boolean withMod) throws Exception {
        if (!ForgeRegistries.BLOCKS.containsKey(new net.minecraft.resources.ResourceLocation(id))) {
            return;
        }
        MachineTest.clear(level, pos);
        TileEntityMekanism tile = (TileEntityMekanism) MachineTest.place(level, pos, id);
        open(Attribute.get(tile.getBlockType(), AttributeGui.class).getProvider(tile).createMenu(74, player.getInventory(), player));
        int n = 0;
        for (Slot slot : menu.slots) {
            for (var item : List.of(Items.STONE, Items.FLINT, Items.COBBLESTONE)) {
                if (!(slot.container instanceof Inventory) && !slot.hasItem() && slot.mayPlace(new ItemStack(item)) && n < 8) {
                    slot.set(of(new ItemStack(item), n % 2 == 0 ? BIG : W));
                    n++;
                }
            }
        }
        check(id + ": has something to sort", true, n > 0);
        sorted(id, withMod, false);
    }

    /** Sophisticated's sort for backpacks and storages adds up in an int. */
    private void sophisticated() throws Exception {
        Method sort = null;
        for (Method method : Class.forName("net.p3pp3rf1y.sophisticatedcore.util.InventorySorter").getMethods()) {
            sort = method.getName().equals("sortHandler") && method.getParameterCount() == 3 ? method : sort;
        }
        Object byName = Class.forName("net.p3pp3rf1y.sophisticatedcore.util.InventorySorter").getField("BY_NAME").get(null);
        for (long[] amounts : new long[][]{{5, 0, 7}, {W, W, W, W, 3}, {BIG, 4, W}}) {
            ItemStackHandler handler = new ItemStackHandler(9);
            BigInteger all = BigInteger.ZERO;
            for (int i = 0; i < amounts.length; i++) {
                handler.setStackInSlot(i, of(new ItemStack(Items.STONE), amounts[i]));
                all = all.add(BigInteger.valueOf(amounts[i]));
            }
            sort.invoke(null, handler, byName, java.util.Set.of());
            BigInteger now = BigInteger.ZERO;
            for (int i = 0; i < 9; i++) {
                now = now.add(BigInteger.valueOf(total(handler.getStackInSlot(i))));
            }
            check("Sophisticated's sort: " + java.util.Arrays.toString(amounts), all, now);
        }
    }
}
