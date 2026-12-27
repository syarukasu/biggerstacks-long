/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.longstack;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import portb.biggerstacks.longstack.compat.SortGuard;

/** Some mods sort with a command. */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Unique
    private SortGuard biggerstacks$guard;

    @Inject(method = "performCommand", at = @At("HEAD"))
    private void begin(ParseResults<CommandSourceStack> parsed, String command, CallbackInfoReturnable<Integer> cir) {
        if (SortGuard.isSort(command) && parsed.getContext().getSource().getEntity() instanceof ServerPlayer player) {
            biggerstacks$guard = SortGuard.begin(player, true);
        }
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void end(ParseResults<CommandSourceStack> parsed, String command, CallbackInfoReturnable<Integer> cir) {
        SortGuard guard = biggerstacks$guard;
        biggerstacks$guard = null;
        SortGuard.end(guard);
    }
}
