package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.BIG;
import static portb.biggerstacks.selftest.SelfTest.W;
import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.of;
import static portb.biggerstacks.selftest.SelfTest.total;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

/** Blocks that hold more than the window: pipes in and out, saving, breaking, clicking, and working. */
final class MachineTest {
    private MachineTest() {
    }

    static BlockEntity place(ServerLevel level, BlockPos pos, String id) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        return level.getBlockEntity(pos);
    }

    static long content(BlockEntity be, Item item) {
        long sum = 0;
        if (be instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                sum += container.getItem(i).is(item) ? total(container.getItem(i)) : 0;
            }
        }
        return sum;
    }

    static long dropped(ServerLevel level, BlockPos pos, Item item) {
        long sum = 0;
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4))) {
            sum += entity.getItem().is(item) ? total(entity.getItem()) : 0;
            entity.discard();
        }
        return sum;
    }

    static void run(ServerLevel level) throws Exception {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "machines"));
        BlockPos pos = new BlockPos(level.getSharedSpawnPos().getX() + 8, 200, level.getSharedSpawnPos().getZ());
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        level.getChunkAt(pos);
        furnace(level, pos, player);
        if (ModList.get().isLoaded("ironchest")) {
            for (String id : new String[]{"iron_chest", "diamond_chest", "trapped_obsidian_chest"}) {
                chest(level, pos, player, "ironchest:" + id);
            }
        }
        if (ModList.get().isLoaded("mekanism")) {
            SharingTest.run();
            MekanismTest.run(level, pos, player);
            MekanismTest.allMachines(level, pos);
            MekanismTest.otherMachines(level, pos);
        }
        level.removeBlock(pos, false);
        if (ModList.get().isLoaded("ae2")) {
            StorageBusTest.run(level, pos);
        }
        level.removeBlock(pos, false);
    }

    private static void chest(ServerLevel level, BlockPos pos, FakePlayer player, String id) throws Exception {
        BlockEntity be = place(level, pos, id);
        IItemHandler pipe = be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        for (int i = 0; i < 4; i++) {
            check(id + ": a pipe pushes a window", true, pipe.insertItem(0, new ItemStack(Items.COBBLESTONE, (int) W), false).isEmpty());
        }
        check(id + ": in one slot", 4 * W, total(((Container) be).getItem(0)));
        AbstractContainerMenu menu = ((MenuProvider) be).createMenu(31, player.getInventory(), player);
        Clicks.run(id, player, menu, 0, Items.COBBLESTONE, () -> content(be, Items.COBBLESTONE), true);
        CompoundTag saved = be.saveWithFullMetadata();
        be.load(saved);
        check(id + ": saved", 4 * W, content(be, Items.COBBLESTONE));
        level.destroyBlock(pos, true);
        check(id + ": broken", 4 * W, dropped(level, pos, Items.COBBLESTONE));
    }

    private static void furnace(ServerLevel level, BlockPos pos, FakePlayer player) throws Exception {
        for (String id : new String[]{"minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker"}) {
            AbstractFurnaceBlockEntity be = (AbstractFurnaceBlockEntity) place(level, pos, id);
            Item input = id.endsWith("smoker") ? Items.BEEF : Items.RAW_GOLD;
            Item output = id.endsWith("smoker") ? Items.COOKED_BEEF : Items.GOLD_INGOT;
            if (output == Items.GOLD_INGOT) {
                input = Items.RAW_COPPER; // gold is limited to 1000 in this test
                output = Items.COPPER_INGOT;
            }
            be.setItem(0, of(new ItemStack(input), BIG));
            be.setItem(1, of(new ItemStack(Items.COAL), BIG));
            be.setItem(2, of(new ItemStack(output), W - 2));
            for (int tick = 0; tick < 1201; tick++) {
                AbstractFurnaceBlockEntity.serverTick(level, pos, be.getBlockState(), be);
            }
            long smelted = BIG - total(be.getItem(0));
            check(id + ": smelts past the window", true, smelted >= 5);
            check(id + ": one output for each input", W - 2 + smelted, total(be.getItem(2)));
            AbstractContainerMenu menu = be.createMenu(32, player.getInventory(), player);
            Item in = input;
            Clicks.run(id + " input", player, menu, 0, in, () -> content(be, in), true);
            Item out = output;
            Clicks.run(id + " output", player, menu, 2, out, () -> content(be, out), false);
            IItemHandler below = be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
            long before = total(be.getItem(0));
            below.insertItem(0, new ItemStack(in, 1000), false);
            check(id + ": a pipe adds input", before + 1000, total(be.getItem(0)));
            level.destroyBlock(pos, true);
            check(id + ": broken", before + 1000, dropped(level, pos, in));
        }
    }

    static int slotOf(AbstractContainerMenu menu, java.util.function.Predicate<Slot> wanted) {
        for (int i = 0; i < menu.slots.size(); i++) {
            if (wanted.test(menu.getSlot(i))) {
                return i;
            }
        }
        throw new IllegalStateException("no such slot");
    }

    static ItemStack blockDrop(ServerLevel level, BlockPos pos, Block block) {
        level.destroyBlock(pos, true);
        ItemStack found = ItemStack.EMPTY;
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4))) {
            if (entity.getItem().is(block.asItem())) {
                found = entity.getItem();
            }
            entity.discard();
        }
        return found;
    }

    static void clear(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
}
