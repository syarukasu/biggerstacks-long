/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.mekanism;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.compat.AddonFactories;

/** All copies of Mekanism's auto-sort in Mekanism Extras, Mekanism: More Machine and Evolved Mekanism Extras. */
@Pseudo
@Mixin(targets = {
        "com.jerry.mekaf.common.tile.TileEntityPressurizedReactingFactory",
        "com.jerry.mekaf.common.tile.base.TileEntityItemToFluidFactory",
        "com.jerry.mekaf.common.tile.base.TileEntityItemToGasFactory",
        "com.jerry.mekaf.common.tile.base.TileEntityItemToItemAdvancedFactory",
        "com.jerry.mekaf.common.tile.base.TileEntityItemToMergedFactory",
        "com.jerry.mekaf.common.tile.base.TileEntityItemToPigmentFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.TileEntityExtraPressurizedReactingFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToFluidFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToGasFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToItemAdvancedFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToMergedFactory",
        "com.jerry.mekanism_extras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToPigmentFactory",
        "com.jerry.mekanism_extras.common.integration.mekmm.tile.TileEntityExtraMoreMachineFactory",
        "com.jerry.mekanism_extras.common.tile.factory.TileEntityExtraFactory",
        "com.jerry.mekmm.common.tile.factory.TileEntityMoreMachineFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.TileEntityEMExtraPressurizedReactingFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.base.TileEntityEMExtraItemToFluidFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.base.TileEntityEMExtraItemToGasFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.base.TileEntityEMExtraItemToItemAdvancedFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.base.TileEntityEMExtraItemToMergedFactory",
        "io.github.masyumero.emextras.common.integration.mekaf.tile.factory.base.TileEntityEMExtraItemToPigmentFactory",
        "io.github.masyumero.emextras.common.integration.mekmm.tile.TileEntityEMExtraMoreMachineFactory",
        "io.github.masyumero.emextras.common.tile.factory.TileEntityEMExtraFactory"
}, remap = false)
public abstract class AddonFactoryMixin {
    @Inject(method = {"sortInventory", "sortInventoryOrTank"}, at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void sortLongStacks(CallbackInfo ci) {
        if (AddonFactories.sort(this)) {
            ci.cancel();
        }
    }
}
