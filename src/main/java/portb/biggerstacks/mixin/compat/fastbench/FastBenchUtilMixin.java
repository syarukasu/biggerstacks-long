/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.fastbench;

import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.BulkCraft;

/** FastWorkbench crafts as long as the recipe matches and there is room, in one loop. */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.fastbench.util.FastBenchUtil", remap = false)
public abstract class FastBenchUtilMixin {
    // "*": both methods of this name.
    // The client and the server of a single player craft in different threads.
    @Unique
    private static final ThreadLocal<int[]> biggerstacks$CRAFTS = ThreadLocal.withInitial(() -> new int[1]);

    @Inject(method = "handleShiftCraft*", at = @At("HEAD"), require = 0, expect = 0)
    private static void start(CallbackInfoReturnable<?> cir) {
        biggerstacks$CRAFTS.get()[0] = 0;
    }

    @Redirect(method = "handleShiftCraft*", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/crafting/Recipe;matches(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Z"), require = 0, expect = 0)
    private static <C extends Container> boolean stopSometime(Recipe<C> recipe, C grid, Level level) {
        return ++biggerstacks$CRAFTS.get()[0] <= BulkCraft.MOST_CRAFTS && recipe.matches(grid, level);
    }
}
