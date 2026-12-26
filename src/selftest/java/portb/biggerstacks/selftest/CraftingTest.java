package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;

/** Crafting tables, the player's own grid and stonecutters. */
final class CraftingTest {
    private final ServerLevel level;
    private final BlockPos pos;
    private final FakePlayer player;
    private AbstractContainerMenu menu;
    private long started;

    private CraftingTest(ServerLevel level) {
        this.level = level;
        pos = new BlockPos(level.getSharedSpawnPos().getX() + 40, 200, level.getSharedSpawnPos().getZ());
        level.getChunkAt(pos);
        player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "crafting"));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    static void run(ServerLevel level) throws Exception {
        CraftingTest test = new CraftingTest(level);
        test.clicks();
        test.crafts();
        test.comesBack();
        test.recipeBook();
        test.stonecutter();
        if (ModList.get().isLoaded("jei")) {
            test.jei();
        }
        // Terminals that craft one by one; loading them shows whether the limits for them still fit.
        String[][] terminals = {{"mekanism", "mekanism.common.content.qio.QIOCraftingWindow"}, {"toms_storage", "com.tom.storagemod.tile.CraftingTerminalBlockEntity"},
                {"integratedterminals", "org.cyclops.integratedterminals.network.packet.TerminalStorageIngredientItemStackCraftingGridShiftClickOutput"}};
        for (String[] terminal : terminals) {
            if (ModList.get().isLoaded(terminal[0])) {
                Class.forName(terminal[1]);
            }
        }
    }

    private void table() {
        player.getInventory().clearContent();
        menu = new CraftingMenu(51, player.getInventory(), ContainerLevelAccess.create(level, pos));
        player.containerMenu = menu;
    }

    /** All of it: in the menu's slots but the output, on the cursor and on the ground. */
    private long all(Item item) {
        long sum = menu.getCarried().is(item) ? total(menu.getCarried()) : 0;
        for (Slot slot : menu.slots) {
            sum += slot.index != output() && slot.getItem().is(item) ? total(slot.getItem()) : 0;
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6))) {
            sum += entity.getItem().is(item) ? total(entity.getItem()) : 0;
        }
        return sum;
    }

    private int output() {
        return menu instanceof StonecutterMenu ? 1 : 0;
    }

    private void cleanUp() {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).forEach(ItemEntity::discard);
    }

    private void put(int slot, Item item, long amount) {
        menu.getSlot(slot).set(of(new ItemStack(item), amount));
        settle();
    }

    /** FastWorkbench looks for the recipe at the end of a tick. */
    static void settle() {
        if (ModList.get().isLoaded("fastbench")) {
            try {
                Method tick = Class.forName("dev.shadowsoffire.fastbench.util.SlotUpdateManager").getMethod("serverTick", TickEvent.ServerTickEvent.class);
                TickEvent.ServerTickEvent event = new TickEvent.ServerTickEvent(TickEvent.Phase.END, () -> true, net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer());
                for (int i = 0; i < 20; i++) {
                    tick.invoke(null, event);
                }
            } catch (ReflectiveOperationException changed) {
                throw new IllegalStateException(changed);
            }
        }
    }

    private void shiftClick(String name, int slot) {
        started = System.nanoTime();
        menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
        long ms = (System.nanoTime() - started) / 1_000_000;
        settle();
        check(name + ": takes no time (" + ms + " ms)", true, ms < 3000);
    }

    private void close() {
        menu.removed(player);
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
    }

    private void clicks() throws Exception {
        table();
        put(1, Items.OAK_LOG, BIG);
        Clicks.run("crafting table", player, menu, 1, Items.OAK_LOG, () -> {
            long sum = 0;
            for (int i = 1; i < 10; i++) {
                sum += total(menu.getSlot(i).getItem());
            }
            return sum;
        }, true);
        close();
        check("crafting table: closing gives all back", BIG, Clicks.held(player, Items.OAK_LOG));

        table();
        for (int i = 10; i < 46; i++) {
            put(i, Items.DIAMOND, 3);
        }
        put(5, Items.OAK_LOG, BIG);
        close();
        check("crafting table: closing with a full inventory drops it", BIG, all(Items.OAK_LOG));
        cleanUp();

        table();
        put(5, Items.OAK_LOG, BIG);
        // The way int code puts something else there.
        menu.getSlot(5).set(new ItemStack(Items.DIRT));
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        check("crafting table: what int code did not see comes back", BIG - W, all(Items.OAK_LOG));

        player.getInventory().clearContent();
        InventoryMenu own = player.inventoryMenu;
        menu = own;
        player.containerMenu = own;
        put(1, Items.OAK_LOG, BIG);
        check("own grid: long", BIG, total(own.getSlot(1).getItem()));
        shiftClick("own grid", 0);
        check("own grid: planks", 4 * BIG, all(Items.OAK_PLANKS));
        check("own grid: used up", 0L, all(Items.OAK_LOG));
        put(2, Items.OAK_LOG, BIG);
        close();
        check("own grid: closing gives all back", BIG, Clicks.held(player, Items.OAK_LOG));
    }

    private void crafts() {
        table();
        put(1, Items.OAK_LOG, BIG);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        check("crafting table: one craft", BIG - 1, all(Items.OAK_LOG));
        check("crafting table: on the cursor", 4, menu.getCarried().getCount());
        shiftClick("crafting table", 0);
        check("crafting table: planks", 4 * BIG, all(Items.OAK_PLANKS));
        check("crafting table: used up", 0L, all(Items.OAK_LOG));

        for (long amount : new long[]{1, 63, 64, 65, 66, 1000, W, W + 1}) {
            table();
            put(1, Items.OAK_PLANKS, amount + 5);
            put(4, Items.OAK_PLANKS, amount);
            shiftClick("sticks of " + amount, 0);
            check("sticks of " + amount, 4 * amount, all(Items.STICK));
            check("sticks of " + amount + ": planks left", 5L, all(Items.OAK_PLANKS));
        }

        table();
        put(1, Items.HONEY_BOTTLE, BIG);
        shiftClick("honey", 0);
        check("honey: sugar", 3 * BIG, all(Items.SUGAR));
        check("honey: bottles come back", BIG, all(Items.GLASS_BOTTLE));
        check("honey: used up", 0L, all(Items.HONEY_BOTTLE));

        // The rules of this test allow 5,000,000,000 iron ingots in a slot.
        table();
        put(1, Items.IRON_BLOCK, BIG);
        shiftClick("full of iron", 0);
        check("full of iron: nothing lost", 9 * BIG, 9 * all(Items.IRON_BLOCK) + all(Items.IRON_INGOT));
        check("full of iron: as much as fits", true, all(Items.IRON_INGOT) > 36 * 5_000_000_000L - 9 && all(Items.IRON_INGOT) <= 36 * 5_000_000_000L);
        check("full of iron: the rest is in the grid", true, total(menu.getSlot(1).getItem()) > BIG / 2);
        cleanUp();
    }

    /** An ingredient that comes back as it was, together with one that is used up, and alone. */
    private void comesBack() {
        var manager = level.getRecipeManager();
        List<Recipe<?>> before = new ArrayList<>(manager.getRecipes());
        List<Recipe<?>> recipes = new ArrayList<>(before);
        recipes.add(new Returning("two", NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.NETHER_STAR), Ingredient.of(Items.CLAY_BALL))));
        recipes.add(new Returning("one", NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.NETHER_STAR))));
        manager.replaceRecipes(recipes);
        try {
            table();
            put(1, Items.NETHER_STAR, BIG);
            put(2, Items.CLAY_BALL, BIG);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            settle();
            check("comes back: after one craft", BIG, all(Items.NETHER_STAR));
            shiftClick("comes back", 0);
            // The last ones can go on alone, by the other recipe.
            check("comes back: nothing used up", BIG, all(Items.NETHER_STAR));
            check("comes back: the other is used up", 0L, all(Items.CLAY_BALL));
            check("comes back: results", true, all(Items.EMERALD) >= BIG);
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            check("comes back: not given back twice", BIG, all(Items.NETHER_STAR));

            table();
            put(1, Items.NETHER_STAR, 1);
            shiftClick("comes back alone", 0);
            check("comes back alone: ends", true, all(Items.EMERALD) > 0 && all(Items.EMERALD) <= 64 * 36);
            check("comes back alone: kept", 1L, all(Items.NETHER_STAR));
        } finally {
            manager.replaceRecipes(before);
        }
    }

    private static final class Returning extends ShapelessRecipe {
        Returning(String name, NonNullList<Ingredient> ingredients) {
            super(new ResourceLocation("biggerstacks_selftest", name), "", CraftingBookCategory.MISC, new ItemStack(Items.EMERALD), ingredients);
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
            NonNullList<ItemStack> back = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
            for (int i = 0; i < back.size(); i++) {
                if (grid.getItem(i).is(Items.NETHER_STAR)) {
                    back.set(i, grid.getItem(i).copyWithCount(1));
                }
            }
            return back;
        }
    }

    private void recipeBook() {
        table();
        Recipe<?> planks = level.getRecipeManager().byKey(new ResourceLocation("oak_planks")).orElseThrow();
        Recipe<?> sticks = level.getRecipeManager().byKey(new ResourceLocation("stick")).orElseThrow();
        player.getRecipeBook().add(planks);
        player.getRecipeBook().add(sticks);
        put(20, Items.OAK_LOG, BIG);
        put(21, Items.OAK_PLANKS, BIG);
        put(1, Items.OAK_LOG, 3 * BIG);
        for (Recipe<?> recipe : new Recipe<?>[]{sticks, planks, sticks, planks}) {
            for (boolean most : new boolean[]{false, true}) {
                started = System.nanoTime();
                place(recipe, most);
                check("recipe book: takes no time", true, System.nanoTime() - started < 3_000_000_000L);
                MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                check("recipe book: logs " + recipe.getId().getPath() + " " + most, 4 * BIG, all(Items.OAK_LOG));
                check("recipe book: planks " + recipe.getId().getPath() + " " + most, BIG, all(Items.OAK_PLANKS));
                check("recipe book: in the grid", true, menu.getSlot(0).hasItem());
            }
        }
        cleanUp();
    }

    @SuppressWarnings("unchecked")
    private void place(Recipe<?> recipe, boolean most) {
        ((CraftingMenu) menu).handlePlacement(most, (CraftingRecipe) recipe, player);
        settle();
    }

    private void stonecutter() {
        player.getInventory().clearContent();
        StonecutterMenu cutter = new StonecutterMenu(52, player.getInventory(), ContainerLevelAccess.create(level, pos));
        menu = cutter;
        player.containerMenu = cutter;
        put(0, Items.STONE, BIG);
        int slabs = 0;
        while (!cutter.getRecipes().get(slabs).getResultItem(level.registryAccess()).is(Items.STONE_SLAB)) {
            slabs++;
        }
        cutter.clickMenuButton(player, slabs);
        check("stonecutter: long", BIG, total(cutter.getSlot(0).getItem()));
        shiftClick("stonecutter", 1);
        check("stonecutter: slabs", 2 * BIG, all(Items.STONE_SLAB));
        check("stonecutter: used up", 0L, all(Items.STONE));
        put(0, Items.STONE, BIG);
        close();
        check("stonecutter: closing gives all back", BIG, Clicks.held(player, Items.STONE));
    }

    /** JEI's "+" with shift: as many as possible. */
    private void jei() throws Exception {
        Class<?> operation = Class.forName("mezz.jei.common.transfer.TransferOperation");
        Method setItems = null;
        for (Method method : Class.forName("mezz.jei.common.transfer.BasicRecipeTransferHandlerServer").getMethods()) {
            setItems = method.getName().equals("setItems") ? method : setItems;
        }
        for (boolean sets : new boolean[]{true, false}) {
            for (long amount : new long[]{50, 5000, BIG}) {
                table();
                put(20, Items.OAK_PLANKS, amount);
                put(21, Items.STICK, 2 * amount);
                put(1, Items.DIRT, BIG);
                put(5, Items.STICK, BIG);
                // A wooden pickaxe: three planks, two sticks.
                List<Object> operations = new ArrayList<>();
                int[][] from = {{20, 1}, {20, 2}, {20, 3}, {21, 5}, {21, 8}};
                for (int[] move : from) {
                    // Newer versions of JEI have a count, too.
                    var constructor = operation.getConstructors()[0];
                    operations.add(constructor.getParameterCount() == 2 ? constructor.newInstance(move[0], move[1]) : constructor.newInstance(move[0], move[1], 1));
                }
                String name = "JEI, " + amount + (sets ? ", sets" : "");
                started = System.nanoTime();
                setItems.invoke(null, player, operations, menu.slots.subList(1, 10), menu.slots.subList(10, 46), true, sets);
                MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
                long ms = (System.nanoTime() - started) / 1_000_000;
                check(name + ": takes no time (" + ms + " ms)", true, ms < 3000);
                settle();
                check(name + ": planks", amount, all(Items.OAK_PLANKS));
                check(name + ": sticks", 2 * amount + BIG, all(Items.STICK));
                check(name + ": dirt", BIG, all(Items.DIRT));
                check(name + ": makes a pickaxe", true, menu.getSlot(0).getItem().is(Items.WOODEN_PICKAXE));
                check(name + ": as many as possible", Math.min(amount / 3, W), (long) menu.getSlot(2).getItem().getCount());
                cleanUp();
            }
        }
    }
}
