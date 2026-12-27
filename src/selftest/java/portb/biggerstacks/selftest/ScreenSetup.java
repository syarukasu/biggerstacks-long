/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.of;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.InterfaceMenu;
import appeng.menu.implementations.SetStockAmountMenu;
import appeng.menu.locator.MenuLocators;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Puts a block with a long stack next to the player and opens it, on the server. */
final class ScreenSetup {
    private static final long AMOUNT = 7_654_321_000_000L;

    private ScreenSetup() {
    }

    private static BlockPos pos(ServerPlayer player) {
        return player.blockPosition().above(2);
    }

    static void placeBlock(ServerPlayer player, String id) {
        player.closeContainer();
        player.getInventory().clearContent();
        BlockPos pos = pos(player);
        BlockEntity be = MachineTest.place(player.serverLevel(), pos, id);
        if (be instanceof Container container) {
            container.setItem(0, of(new ItemStack(Items.COBBLESTONE), AMOUNT));
        } else {
            MekanismTest.fill(be, of(new ItemStack(Items.COBBLESTONE), AMOUNT));
        }
    }

    static void few(ServerPlayer player) {
        ((Container) player.level().getBlockEntity(pos(player))).setItem(0, new ItemStack(Items.COBBLESTONE, 3));
    }

    static void unsorted(ServerPlayer player) {
        Container chest = (Container) player.level().getBlockEntity(pos(player));
        chest.clearContent();
        chest.setItem(10, SelfTest.of(new ItemStack(Items.COBBLESTONE), 5_000_000_000_000L));
        chest.setItem(12, SelfTest.of(new ItemStack(Items.COBBLESTONE), 3_000_000_000_000L));
        chest.setItem(20, new ItemStack(Items.COBBLESTONE, 3));
    }

    /** Read from the menu, as a test on the client's thread cannot ask the level. */
    static String chest(ServerPlayer player) {
        long total = 0;
        int stacks = 0;
        for (int i = 0; i < 27; i++) {
            ItemStack stack = player.containerMenu.getSlot(i).getItem();
            total += SelfTest.total(stack);
            stacks += stack.isEmpty() ? 0 : 1;
        }
        return (stacks == 1 ? "one stack" : stacks + " stacks") + " of " + total;
    }

    static void placeTable(ServerPlayer player, String id) {
        player.closeContainer();
        player.getInventory().clearContent();
        player.level().setBlockAndUpdate(pos(player), net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(id)).defaultBlockState());
        player.getInventory().setItem(0, of(new ItemStack(Items.OAK_LOG), AMOUNT));
    }

    static void openBlock(ServerPlayer player) {
        BlockPos pos = pos(player);
        player.level().getBlockState(pos).use(player.level(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    static void placeInterface(ServerPlayer player) {
        player.closeContainer();
        player.getInventory().clearContent();
        InterfaceBlockEntity be = (InterfaceBlockEntity) MachineTest.place(player.serverLevel(), pos(player), "ae2:interface");
        be.getInterfaceLogic().getStorage().setStack(0, new GenericStack(AEItemKey.of(Items.COBBLESTONE), AMOUNT));
        be.getInterfaceLogic().getConfig().setStack(1, new GenericStack(AEItemKey.of(Items.GLASS), 3_000_000_000L));
    }

    static void openInterface(ServerPlayer player) {
        MenuOpener.open(InterfaceMenu.TYPE, player, MenuLocators.forBlockEntity(player.level().getBlockEntity(pos(player))));
    }

    static void openStockAmount(ServerPlayer player) {
        InterfaceBlockEntity be = (InterfaceBlockEntity) player.level().getBlockEntity(pos(player));
        SetStockAmountMenu.open(player, MenuLocators.forBlockEntity(be), 1, AEItemKey.of(Items.GLASS), 3);
    }

    static long stockAmount(ServerPlayer player) {
        return ((InterfaceBlockEntity) player.level().getBlockEntity(pos(player))).getInterfaceLogic().getConfig().getAmount(1);
    }
}
