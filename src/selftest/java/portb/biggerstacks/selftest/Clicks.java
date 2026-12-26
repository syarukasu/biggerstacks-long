package portb.biggerstacks.selftest;

import static portb.biggerstacks.selftest.SelfTest.check;
import static portb.biggerstacks.selftest.SelfTest.total;

import java.util.function.LongSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import portb.biggerstacks.longstack.LongStacks;

/** Every click on one slot of a menu, each of which must neither lose nor create an item. */
final class Clicks {
    private Clicks() {
    }

    static long held(Player player, Item item) {
        long sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            sum += stack.is(item) ? total(stack) : 0;
        }
        ItemStack carried = player.containerMenu.getCarried();
        return sum + (carried.is(item) ? total(carried) : 0);
    }

    /**
     * @param stored the items the slot's owner really has, counted where it keeps them
     * @param takesInput whether a player may put the item there
     */
    static void run(String name, Player player, AbstractContainerMenu menu, int index, Item item, LongSupplier stored, boolean takesInput) throws Exception {
        player.containerMenu = menu;
        Slot slot = menu.getSlot(index);
        long all = stored.getAsLong() + held(player, item);
        LongSupplier now = () -> stored.getAsLong() + held(player, item);

        menu.clicked(index, 0, ClickType.PICKUP, player);
        check(name + ": left click takes all", all, held(player, item));
        check(name + ": and nothing is left", 0L, stored.getAsLong());
        if (takesInput) {
            menu.clicked(index, 1, ClickType.PICKUP, player);
            check(name + ": right click places one", 1L, stored.getAsLong());
            menu.clicked(index, 0, ClickType.PICKUP, player);
            check(name + ": left click puts all back", all, stored.getAsLong());
            check(name + ": nothing created", all, now.getAsLong());
            menu.clicked(index, 1, ClickType.PICKUP, player);
            check(name + ": right click takes half", all - all / 2, held(player, item));
            check(name + ": half stays", all / 2, stored.getAsLong());
            menu.clicked(index, 0, ClickType.PICKUP, player);
            check(name + ": merged again", all, stored.getAsLong());

            menu.clicked(index, 0, ClickType.QUICK_MOVE, player);
            check(name + ": shift click out", all, held(player, item));
            check(name + ": shift click out keeps the total", all, now.getAsLong());
            int from = 0;
            while (menu.getSlot(from).container != player.getInventory() || !menu.getSlot(from).getItem().is(item)) {
                from++;
            }
            menu.clicked(from, 0, ClickType.QUICK_MOVE, player);
            check(name + ": shift click in", all, stored.getAsLong());
            check(name + ": shift click in keeps the total", all, now.getAsLong());

            menu.clicked(index, 8, ClickType.SWAP, player);
            check(name + ": number key out", all, total(player.getInventory().getItem(8)));
            check(name + ": number key keeps the total", all, now.getAsLong());
            menu.clicked(index, 8, ClickType.SWAP, player);
            check(name + ": number key in", all, stored.getAsLong());
            check(name + ": number key in keeps the total", all, now.getAsLong());
        } else {
            menu.setCarried(ItemStack.EMPTY);
            return;
        }

        if (ModList.get().isLoaded("stack64_taker")) {
            int id = menu.containerId;
            SelfTest.invoke("TakeAmountSlotPacket", "takeAmountFromNormalSlot", player, id, index, 5L);
            check(name + ": Stack64 Taker keeps the total", all, now.getAsLong());
            SelfTest.LOGGER.info("     {}: Stack64 Taker took {}", name, total(menu.getCarried()));
            menu.clicked(index, 0, ClickType.PICKUP, player);
            check(name + ": put back", all, stored.getAsLong());
        }

        // Throwing drops one window; count it in the world.
        slot = menu.getSlot(index);
        ItemStack thrown = slot.safeTake(slot.getItem().getCount(), Integer.MAX_VALUE, player);
        check(name + ": int code takes a window", (long) LongStacks.WINDOW, total(thrown));
        check(name + ": and leaves the rest", all - LongStacks.WINDOW, stored.getAsLong());
        ItemStack few = slot.safeTake(7, Integer.MAX_VALUE, player);
        check(name + ": int code takes seven", 7L, total(few));
        check(name + ": seven less", all - LongStacks.WINDOW - 7, stored.getAsLong());
        menu.setCarried(thrown);
        menu.clicked(index, 0, ClickType.PICKUP, player);
        menu.setCarried(few);
        menu.clicked(index, 0, ClickType.PICKUP, player);
        check(name + ": all of it back", all, stored.getAsLong());
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        check(name + ": nothing given back twice", all, now.getAsLong());
    }
}
