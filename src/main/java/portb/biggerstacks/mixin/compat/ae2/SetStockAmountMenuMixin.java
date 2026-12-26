/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.helpers.InterfaceLogicHost;
import appeng.menu.AEBaseMenu;
import appeng.menu.ISubMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.SetStockAmountMenu;
import java.util.Objects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.LongStockMenu;

/** The amount an interface keeps in stock may be a long; AE2's menu sends it as an int. */
@Mixin(value = SetStockAmountMenu.class, remap = false)
public abstract class SetStockAmountMenuMixin extends AEBaseMenu implements LongStockMenu {
    private static final String BIGGERSTACKS_SET_AMOUNT = "biggerstacksSetStockAmount";

    @Shadow
    private AEKey whatToStock;
    @Shadow
    private int slot;
    @Shadow
    @Final
    private InterfaceLogicHost host;

    @GuiSync(1001)
    public long biggerstacks$initialAmount = -1;
    @GuiSync(1002)
    public long biggerstacks$maxAmount = -1;

    private SetStockAmountMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void registerLongAction(CallbackInfo ci) {
        registerClientAction(BIGGERSTACKS_SET_AMOUNT, Long.class, this::biggerstacks$confirm);
    }

    @Inject(method = "setWhatToStock", at = @At("RETURN"))
    private void readLongAmounts(int slot, AEKey what, int initialAmount, CallbackInfo ci) {
        biggerstacks$initialAmount = host.getConfig().getAmount(slot);
        biggerstacks$maxAmount = host.getConfig().getMaxAmount(what);
    }

    @Override
    public long biggerstacks$getInitialAmount() {
        return biggerstacks$initialAmount;
    }

    @Override
    public long biggerstacks$getMaxAmount() {
        return biggerstacks$maxAmount;
    }

    @Override
    public void biggerstacks$confirm(long amount) {
        if (isClientSide()) {
            sendClientAction(BIGGERSTACKS_SET_AMOUNT, amount);
            return;
        }
        // As SetStockAmountMenu.confirm.
        if (Objects.equals(host.getConfig().getKey(slot), whatToStock)) {
            long stocked = Math.min(amount, host.getConfig().getMaxAmount(whatToStock));
            host.getConfig().setStack(slot, stocked <= 0 ? null : new GenericStack(whatToStock, stocked));
        }
        host.returnToMainMenu(getPlayer(), (ISubMenu) (Object) this);
    }
}
