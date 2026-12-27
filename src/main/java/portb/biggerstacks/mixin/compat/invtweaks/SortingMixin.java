/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.invtweaks;

import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.SortingMods;

/** The sort of chests, machines and all other menus. */
@Pseudo
@Mixin(targets = "invtweaks.util.Sorting", remap = false)
public abstract class SortingMixin {
    @Inject(method = "inventorySortServer", at = @At("HEAD"), cancellable = true)
    private static void sortLongStacks(ServerPlayer player, List<Slot> slots, CallbackInfo ci) {
        // The order Inventory Tweaks uses.
        if (SortingMods.sort(slots, Comparator.comparing((ItemStack stack) -> ForgeRegistries.ITEMS.getKey(stack.getItem())))) {
            ci.cancel();
        }
    }
}
