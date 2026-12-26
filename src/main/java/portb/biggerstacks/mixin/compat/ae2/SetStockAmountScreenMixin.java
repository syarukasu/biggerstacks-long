/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.me.crafting.SetStockAmountScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.implementations.SetStockAmountMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.LongStockMenu;

@Mixin(value = SetStockAmountScreen.class, remap = false)
public abstract class SetStockAmountScreenMixin extends AEBaseScreen<SetStockAmountMenu> {
    @Shadow
    @Final
    private NumberEntryWidget amount;

    private SetStockAmountScreenMixin(SetStockAmountMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @ModifyArg(method = "updateBeforeRender", at = @At(value = "INVOKE", target = "Lappeng/client/gui/widgets/NumberEntryWidget;setLongValue(J)V"))
    private long showLongAmount(long shown) {
        long real = ((LongStockMenu) menu).biggerstacks$getInitialAmount();
        return real >= 0 ? real : shown;
    }

    @ModifyArg(method = "updateBeforeRender", at = @At(value = "INVOKE", target = "Lappeng/client/gui/widgets/NumberEntryWidget;setMaxValue(J)V"))
    private long allowLongAmount(long shown) {
        long real = ((LongStockMenu) menu).biggerstacks$getMaxAmount();
        return real >= 0 ? real : shown;
    }

    @Inject(method = "confirm", at = @At("HEAD"), cancellable = true)
    private void confirmLongAmount(CallbackInfo ci) {
        amount.getLongValue().ifPresent(((LongStockMenu) menu)::biggerstacks$confirm);
        ci.cancel();
    }
}
