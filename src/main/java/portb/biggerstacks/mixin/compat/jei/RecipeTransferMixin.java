/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.jei;

import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.compat.JeiTransfer;

/** Other versions of JEI may do this in another way, and then keep doing it. */
@Pseudo
@Mixin(targets = "mezz.jei.common.transfer.BasicRecipeTransferHandlerServer", remap = false)
public abstract class RecipeTransferMixin {
    @Inject(method = "takeItemsFromInventory(Lnet/minecraft/world/entity/player/Player;Ljava/util/Map;Ljava/util/List;Ljava/util/List;ZZ)Ljava/util/Map;",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void takeAtOnce(Player player, Map<Slot, ?> required, List<Slot> grid, List<Slot> inventory, boolean completeSets, boolean most,
                                   CallbackInfoReturnable<Map<Slot, ItemStack>> cir) {
        Map<Slot, ItemStack> taken = most ? JeiTransfer.take(player, required, grid, inventory, completeSets) : null;
        if (taken != null) {
            cir.setReturnValue(taken);
        }
    }

    @Inject(method = "takeItemsFromInventory(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;Ljava/util/List;Ljava/util/List;ZZ)Ljava/util/Map;",
            at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void takeAtOnce(Player player, List<?> required, List<Slot> grid, List<Slot> inventory, boolean completeSets, boolean most,
                                   CallbackInfoReturnable<Map<Slot, ItemStack>> cir) {
        Map<Slot, ItemStack> taken = most ? JeiTransfer.take(player, required, grid, inventory, completeSets) : null;
        if (taken != null) {
            cir.setReturnValue(taken);
        }
    }

    @Inject(method = "clearCraftingGrid(Ljava/util/List;Lnet/minecraft/world/entity/player/Player;)Ljava/util/List;", at = @At("HEAD"), require = 0, expect = 0)
    private static void giveOverflow(List<Slot> grid, Player player, CallbackInfoReturnable<List<ItemStack>> cir) {
        JeiTransfer.giveOverflow(grid, player);
    }
}
