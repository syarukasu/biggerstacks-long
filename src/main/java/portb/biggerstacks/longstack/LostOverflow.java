/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Int code that uses up the stack in a player's hand or cursor (say, a terminal of another mod) puts an empty stack
 * there once the window is gone. Such stacks are remembered here, and if nothing else holds one at the end of the
 * tick, its overflow goes back to the player.
 */
public final class LostOverflow {
    /** Implemented by Inventory and AbstractContainerMenu. */
    public interface Source {
        List<Replaced> biggerstacks$takeReplaced();

        /** Only menus: for a stack in their crafting grid. */
        default void biggerstacks$remember(ItemStack old, ItemStack now, Predicate<Object> isSource) {
        }
    }

    /** A stack that was taken out, and how often it had been put somewhere until then. */
    public record Replaced(ItemStack stack, int placements) {
    }

    private LostOverflow() {
    }

    /**
     * Adds a stack that is being replaced to the list, creating it if needed.
     * Does nothing if the stack was already put somewhere else.
     */
    public static List<Replaced> remember(List<Replaced> replaced, ItemStack old, ItemStack now, Predicate<Object> isSource) {
        StackData data = data(old);
        if (old == now || data == null || data.overflow <= 0 
                // A stack that grew past the window where it is has no owner noted yet.
                || (data.owner != null && !isSource.test(data.owner))) {
            return replaced;
        }
        List<Replaced> list = replaced == null ? new ArrayList<>() : replaced;
        list.add(new Replaced(old, data.placements));
        return list;
    }

    private static StackData data(ItemStack stack) {
        return ((LongStackAccess) (Object) stack).biggerstacks$getData();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Player player = event.player;
            giveBack(player, player.containerMenu);
            giveBack(player, player.inventoryMenu);
            giveBack(player, player.getInventory());
        }
    }

    public static void giveBack(Player player, Object source) {
        if (source == null) {
            return;
        }
        List<Replaced> replaced = ((Source) source).biggerstacks$takeReplaced();
        if (replaced == null || player.level().isClientSide || player.getAbilities().instabuild) {
            return;
        }
        for (Replaced entry : replaced) {
            ItemStack stack = entry.stack();
            StackData data = data(stack);
            if (data == null || data.overflow <= 0 || data.owner != null || data.placements != entry.placements()) {
                continue;
            }
            ItemStack rest = LongStacks.copyWithTotal(stack, data.overflow);
            data.overflow = 0;
            player.getInventory().add(rest);
            if (!rest.isEmpty()) {
                player.drop(rest, false);
            }
        }
    }
}
