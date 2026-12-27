package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.MekanismAPI;
import mekanism.api.Upgrade;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.infuse.InfusionStack;
import mekanism.api.chemical.pigment.PigmentStack;
import mekanism.api.chemical.slurry.SlurryStack;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.compat.MekanismSlots;

/** Every machine of Mekanism and of the mods that build on it: whatever they do with their slots, no item may appear or vanish. */
final class AddonTest {
    private static final List<Item> ITEMS = ForgeRegistries.ITEMS.getValues().stream()
            .filter(item -> LongStacks.limit(new ItemStack(item)) == Long.MAX_VALUE).toList();
    private static final Map<String, Item> ACCEPTED = new HashMap<>();
    private static final Map<String, int[]> PER_MOD = new TreeMap<>();

    private AddonTest() {
    }

    static void run(ServerLevel level, BlockPos pos) {
        // Several servers can share the work: -Dbiggerstacks.selftest.shard=0/3
        String[] shard = System.getProperty("biggerstacks.selftest.shard", "0/1").split("/");
        int index = 0;
        for (var entry : ForgeRegistries.BLOCKS.getEntries()) {
            String id = entry.getKey().location().toString();
            if (id.startsWith("framedblocks:") || !(entry.getValue() instanceof EntityBlock) || index++ % Integer.parseInt(shard[1]) != Integer.parseInt(shard[0])) {
                continue;
            }
            int[] counts = PER_MOD.computeIfAbsent(entry.getKey().location().getNamespace(), mod -> new int[4]);
            for (int part = 0; part < 4; part++) {
                MachineTest.clear(level, pos);
                try {
                    if (!(MachineTest.place(level, pos, id) instanceof TileEntityMekanism tile) || !tile.hasInventory()) {
                        break;
                    }
                    boolean done = switch (part) {
                        case 0 -> slots(id, tile);
                        case 1 -> sorting(level, pos, id, tile, true);
                        case 2 -> sorting(level, pos, id, tile, false);
                        default -> working(level, pos, id, tile);
                    };
                    counts[part] += done ? 1 : 0;
                } catch (Throwable problem) {
                    SelfTest.LOGGER.error("addon", problem);
                    check(id + ": part " + part, "no error", problem.toString());
                }
            }
        }
        MachineTest.clear(level, pos);
        PER_MOD.forEach((mod, counts) -> {
            if (counts[0] > 0) {
                SelfTest.LOGGER.info("     addon {}: slots of {}, sorting of {} and {}, work of {}", mod, counts[0], counts[1], counts[2], counts[3]);
            }
        });
    }

    private static List<IInventorySlot> slotsOf(TileEntityMekanism tile) {
        return tile.getInventorySlots(null);
    }

    private static Map<Item, Long> content(TileEntityMekanism tile) {
        Map<Item, Long> content = new TreeMap<>(java.util.Comparator.comparing(item -> ForgeRegistries.ITEMS.getKey(item).toString()));
        for (IInventorySlot slot : slotsOf(tile)) {
            if (!slot.isEmpty()) {
                content.merge(slot.getStack().getItem(), total(slot.getStack()), Long::sum);
            }
        }
        return content;
    }

    private static Item accepted(TileEntityMekanism tile, int index) {
        IInventorySlot slot = slotsOf(tile).get(index);
        return ACCEPTED.computeIfAbsent(tile.getClass().getName() + index + slot.getClass().getName(), key -> {
            for (Item known : List.copyOf(ACCEPTED.values())) {
                if (slot.insertItem(new ItemStack(known), Action.SIMULATE, AutomationType.INTERNAL).isEmpty()) {
                    return known;
                }
            }
            return ITEMS.stream().filter(item -> slot.insertItem(new ItemStack(item), Action.SIMULATE, AutomationType.INTERNAL).isEmpty())
                    .findFirst().orElse(null);
        });
    }

    private static boolean slots(String id, TileEntityMekanism tile) {
        List<String> bad = new ArrayList<>();
        int tested = 0;
        for (int i = 0; i < slotsOf(tile).size(); i++) {
            IInventorySlot slot = slotsOf(tile).get(i);
            Item item = accepted(tile, i);
            if (item == null || !slot.getClass().getName().contains("Slot") || slot.getClass().getSimpleName().contains("Ghost") || id.endsWith("creative_bin")) {
                continue;
            }
            tested++;
            long in = 0;
            for (int n = 0; n < 4; n++) {
                in += W - total(slot.insertItem(new ItemStack(item, (int) W), Action.EXECUTE, AutomationType.INTERNAL));
            }
            long most = MekanismSlots.isLong(slot) ? 4 * W : slot.getLimit(new ItemStack(item));
            if (total(slot.getStack()) != in || in > most) {
                bad.add(i + " " + slot.getClass().getSimpleName() + " took " + in + ", has " + total(slot.getStack()) + ", limit " + slot.getLimit(new ItemStack(item)));
            }
            in -= slot.extractItem((int) W - 7, Action.EXECUTE, AutomationType.INTERNAL).getCount();
            slot.deserializeNBT(slot.serializeNBT());
            if (total(slot.getStack()) != in) {
                bad.add(i + " " + slot.getClass().getSimpleName() + " after taking and saving " + in + ", has " + total(slot.getStack()));
            }
        }
        if (tested > 0) {
            check(id + ": slots keep what they take", "[]", bad.toString());
        }
        return tested > 0;
    }

    /** @return whether the machine can sort at all */
    static boolean sort(TileEntityMekanism tile) {
        boolean sorts = false;
        for (Class<?> type = tile.getClass(); type != TileEntityMekanism.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getName().equals("sorting") && field.getType() == boolean.class) {
                    try {
                        field.setAccessible(true);
                        field.setBoolean(tile, true);
                        sorts = true;
                    } catch (IllegalAccessException impossible) {
                        throw new IllegalStateException(impossible);
                    }
                }
            }
        }
        return sorts;
    }

    static void tick(ServerLevel level, BlockPos pos, TileEntityMekanism tile, int ticks, boolean energy) {
        for (int i = 0; i < ticks; i++) {
            if (energy) {
                tile.getEnergyContainers(null).forEach(container -> container.setEnergy(container.getMaxEnergy()));
            }
            TileEntityMekanism.tickServer(level, pos, tile.getBlockState(), tile);
        }
    }

    /** Fills all inputs, or the first of each kind, and lets the machine sort without energy. */
    private static boolean sorting(ServerLevel level, BlockPos pos, String id, TileEntityMekanism tile, boolean all) {
        sort(tile);
        Map<Item, Integer> filled = new HashMap<>();
        for (int i = 0; i < slotsOf(tile).size(); i++) {
            IInventorySlot slot = slotsOf(tile).get(i);
            Item item = slot instanceof InputInventorySlot && slot.isEmpty() ? accepted(tile, i) : null;
            if (item != null && (all || !filled.containsKey(item)) && slot.isItemValid(new ItemStack(item))) {
                slot.setStack(of(new ItemStack(item), MekanismSlots.isLong(slot) ? BIG : W));
                filled.merge(item, 1, Integer::sum);
            }
        }
        if (filled.isEmpty()) {
            return false;
        }
        Map<Item, Long> before = content(tile);
        String slots = shown(tile);
        long chemicals = chemicals(tile);
        tick(level, pos, tile, 3, false);
        Map<Item, Long> after = content(tile);
        // Without energy only machines that need none may use something: those have made something of it.
        if (chemicals == chemicals(tile) && after.keySet().equals(before.keySet())) {
            if (!before.equals(after)) {
                SelfTest.LOGGER.info("     {}: {} -> {}", id, slots, shown(tile));
            }
            check(id + ": " + (all ? "all inputs full" : "one input full") + ", nothing lost", before.toString(), after.toString());
        } else {
            SelfTest.LOGGER.info("     {}: works without energy, {} -> {}", id, before, after);
        }
        return true;
    }

    private static String shown(TileEntityMekanism tile) {
        return slotsOf(tile).stream().map(slot -> slot.getClass().getSimpleName().replaceAll("[a-z]", "") + " " + total(slot.getStack())).toList().toString();
    }

    private static long chemicals(TileEntityMekanism tile) {
        long sum = 0;
        for (var tanks : List.of(tile.getGasTanks(null), tile.getInfusionTanks(null), tile.getPigmentTanks(null), tile.getSlurryTanks(null))) {
            for (var tank : tanks) {
                sum += tank.getStored();
            }
        }
        return sum + tile.getFluidTanks(null).stream().mapToLong(tank -> tank.getFluidAmount()).sum();
    }

    private static Class<?> owner(Object object, java.util.function.Predicate<Class<?>> has) {
        Class<?> type = object.getClass();
        while (!has.test(type)) {
            type = type.getSuperclass();
        }
        return type;
    }

    private static Object field(Object object, String name) throws ReflectiveOperationException {
        Field field = owner(object, type -> java.util.Arrays.stream(type.getDeclaredFields()).anyMatch(f -> f.getName().equals(name))).getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    /** Astral Mekanism's machines that share out or use up a slot by hand. */
    static void astral(ServerLevel level, BlockPos pos) throws Exception {
        int found = 0;
        for (var entry : ForgeRegistries.BLOCKS.getEntries()) {
            String id = entry.getKey().location().toString();
            if (!id.startsWith("astral_mekanism:") || !(entry.getValue() instanceof EntityBlock)) {
                continue;
            }
            MachineTest.clear(level, pos);
            if (!(MachineTest.place(level, pos, id) instanceof TileEntityMekanism tile)) {
                continue;
            }
            String type = tile.getClass().getSimpleName();
            if (type.endsWith("FormulaicAssemblicator")) {
                found++;
                assemblicator(id, tile);
            } else if (type.equals("BEMekanicalMatterCondenser")) {
                found++;
                IInventorySlot input = (IInventorySlot) field(tile, "inputSlot");
                for (Object mode : field(tile, "mode").getClass().getEnumConstants()) {
                    if (mode.toString().equals("SINGULARITY")) {
                        Field field = tile.getClass().getDeclaredField("mode");
                        field.setAccessible(true);
                        field.set(tile, mode);
                    }
                }
                input.setStack(of(new ItemStack(net.minecraft.world.item.Items.STONE), 5 * W + 11));
                tick(level, pos, tile, 3, true);
                double power = (double) field(tile, "storedPower") + 256000.0 * content(tile).entrySet().stream()
                        .filter(e -> e.getKey().toString().contains("singularity")).mapToLong(Map.Entry::getValue).sum();
                check(id + ": power for what it used, 3 times", 3.0 * W, power);
                check(id + ": the rest is still there", 2 * W + 11, total(input.getStack()));
            }
        }
        check("astral_mekanism: assemblicators and condenser", true, found >= 3);
        MachineTest.clear(level, pos);
    }

    private static void assemblicator(String id, TileEntityMekanism tile) throws ReflectiveOperationException {
        var stone = net.minecraft.world.item.Items.STONE;
        var ingredients = (net.minecraft.world.item.crafting.Ingredient[]) field(tile, "savedIngredients");
        java.util.Arrays.fill(ingredients, net.minecraft.world.item.crafting.Ingredient.of(stone));
        IInventorySlot[] inputs = (IInventorySlot[]) field(tile, "inputSlots");
        long[][] fillings = {{BIG, 0, 0, 0, 0, 0, 0, 0, 0}, {BIG, 5, BIG + 7, W, 3 * W, 0, 64, W - 1, W + 1}, {W, W, W, W, W, W, W, W, W}, {100, 0, 3, 0, 0, 0, 0, 0, 0}};
        for (long[] filling : fillings) {
            long sum = 0;
            for (int i = 0; i < 9; i++) {
                inputs[i].setEmpty();
                if (filling[i] > 0) {
                    inputs[i].setStack(of(new ItemStack(stone), filling[i]));
                }
                sum += filling[i];
            }
            var sort = owner(tile, type -> java.util.Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().equals("runSort"))).getDeclaredMethod("runSort");
            sort.setAccessible(true);
            for (int n = 0; n < 3; n++) {
                sort.invoke(tile);
            }
            check(id + ": shares out " + java.util.Arrays.toString(filling), sum, java.util.Arrays.stream(inputs).mapToLong(slot -> total(slot.getStack())).sum());
            check(id + ": every slot gets some", true, java.util.Arrays.stream(inputs).noneMatch(IInventorySlot::isEmpty));
        }
    }

    /** What a machine makes of a few items it also has to make of many, with all its upgrades. */
    private static boolean working(ServerLevel level, BlockPos pos, String id, TileEntityMekanism tile) {
        if (id.contains("bin") || slotsOf(tile).stream().noneMatch(InputInventorySlot.class::isInstance)) {
            return false;
        }
        Map<Item, Long> few = work(level, pos, tile, 6000, 1);
        if (few.values().stream().noneMatch(n -> n < 0) || few.values().stream().noneMatch(n -> n > 0)) {
            return false;
        }
        MachineTest.clear(level, pos);
        tile = (TileEntityMekanism) MachineTest.place(level, pos, id);
        Map<Item, Long> many = work(level, pos, tile, BIG, W);
        Item used = few.entrySet().stream().filter(e -> e.getValue() < 0).findFirst().orElseThrow().getKey();
        long usedFew = -few.get(used);
        long usedMany = -many.getOrDefault(used, 0L);
        for (Map.Entry<Item, Long> entry : few.entrySet()) {
            long n = entry.getValue();
            if (usedFew > 0 && n > 0 && (n < usedFew || entry.getKey().toString().contains("sawdust"))) {
                // One in so many, or by chance.
                double few1 = (double) n / usedFew;
                double many1 = (double) many.getOrDefault(entry.getKey(), 0L) / usedMany;
                check(id + ": " + entry.getKey() + " for each " + used + ", about " + few1, true, n < 100 || Math.abs(many1 / few1 - 1) < 0.25);
            } else if (usedFew > 0 && n % usedFew == 0) {
                double each = (double) n / usedFew;
                long expected = n / usedFew * usedMany;
                check(id + ": " + entry.getKey() + " for each " + used + " (" + each + ")", expected, many.getOrDefault(entry.getKey(), 0L));
            } else {
                SelfTest.LOGGER.info("     {}: {} by chance, {} of {}, {} of {}", id, entry.getKey(), n, usedFew, many.get(entry.getKey()), usedMany);
            }
        }
        if (usedMany <= 0) {
            check(id + ": works with many", true, false);
        }
        return true;
    }

    private static Map<Item, Long> work(ServerLevel level, BlockPos pos, TileEntityMekanism tile, long amount, long chemicals) {
        sort(tile);
        if (tile.supportsUpgrades()) {
            for (Upgrade upgrade : Upgrade.values()) {
                if (tile.getComponent().supports(upgrade) && !upgrade.name().contains("COBBLE")) {
                    tile.getComponent().addUpgrades(upgrade, upgrade.getMax());
                }
            }
        }
        for (int i = 0; i < slotsOf(tile).size(); i++) {
            IInventorySlot slot = slotsOf(tile).get(i);
            if (slot instanceof InputInventorySlot && slot.isEmpty()) {
                Item item = accepted(tile, i);
                if (item == null || !slot.isItemValid(new ItemStack(item))) {
                    item = ITEMS.stream().filter(other -> slot.isItemValid(new ItemStack(other))).findFirst().orElse(null);
                }
                if (item != null) {
                    slot.setStack(of(new ItemStack(item), MekanismSlots.isLong(slot) ? amount : Math.min(amount, W)));
                }
            }
        }
        fill(tile);
        Map<Item, Long> before = content(tile);
        for (int i = 0; i < 60; i++) {
            fill(tile);
            tick(level, pos, tile, 5, true);
        }
        Map<Item, Long> change = content(tile);
        before.forEach((item, n) -> change.merge(item, -n, Long::sum));
        change.values().removeIf(n -> n == 0);
        return change;
    }

    private static void fill(TileEntityMekanism tile) {
        for (var tank : tile.getGasTanks(null)) {
            MekanismAPI.gasRegistry().getValues().stream().filter(g -> !g.isEmptyType() && !tank.isEmpty() ? tank.isTypeEqual(g) : tank.isValid(new GasStack(g, 1)))
                    .findFirst().ifPresent(g -> tank.insert(new GasStack(g, tank.getCapacity()), Action.EXECUTE, AutomationType.EXTERNAL));
        }
        for (var tank : tile.getInfusionTanks(null)) {
            MekanismAPI.infuseTypeRegistry().getValues().stream().filter(g -> !g.isEmptyType() && tank.isValid(new InfusionStack(g, 1)))
                    .findFirst().ifPresent(g -> tank.insert(new InfusionStack(g, tank.getCapacity()), Action.EXECUTE, AutomationType.EXTERNAL));
        }
        for (var tank : tile.getPigmentTanks(null)) {
            MekanismAPI.pigmentRegistry().getValues().stream().filter(g -> !g.isEmptyType() && tank.isValid(new PigmentStack(g, 1)))
                    .findFirst().ifPresent(g -> tank.insert(new PigmentStack(g, tank.getCapacity()), Action.EXECUTE, AutomationType.EXTERNAL));
        }
        for (var tank : tile.getSlurryTanks(null)) {
            MekanismAPI.slurryRegistry().getValues().stream().filter(g -> !g.isEmptyType() && tank.isValid(new SlurryStack(g, 1)))
                    .findFirst().ifPresent(g -> tank.insert(new SlurryStack(g, tank.getCapacity()), Action.EXECUTE, AutomationType.EXTERNAL));
        }
        for (var tank : tile.getFluidTanks(null)) {
            for (Fluid fluid : ForgeRegistries.FLUIDS.getValues()) {
                FluidStack stack = new FluidStack(fluid, tank.getCapacity());
                if (!stack.isEmpty() && tank.isFluidValid(stack)) {
                    tank.insert(stack, Action.EXECUTE, AutomationType.EXTERNAL);
                    break;
                }
            }
        }
    }
}
