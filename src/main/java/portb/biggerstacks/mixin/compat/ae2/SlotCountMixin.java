/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.compat.ae2;

import appeng.client.gui.AEBaseScreen;
import appeng.menu.slot.AppEngSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.longstack.LongStacks;

/**
 * AE2 Overclocked draws the counts in AE2's screens itself, by what getCount() shows. The lowest priority runs first:
 * stacks beyond the window are drawn as everywhere else, all others as it likes.
 */
@Mixin(value = AEBaseScreen.class, priority = 500)
public abstract class SlotCountMixin {
    @Inject(method = "renderAppEngSlot", at = @At("HEAD"), cancellable = true, remap = false)
    private void drawLongStack(GuiGraphics graphics, AppEngSlot slot, CallbackInfo ci) {
        if (slot.isHideAmount() || !LongStacks.hasOverflow(slot.getItem())) {
            return;
        }
        // As AE2 does.
        if (slot.renderIconWithItem() && slot.isSlotEnabled() && slot.getIcon() != null) {
            slot.getIcon().getBlitter().dest(slot.x, slot.y).opacity(slot.getOpacityOfIcon()).blit(graphics);
        }
        if (!slot.isValid()) {
            graphics.fill(slot.x, slot.y, 16 + slot.x, 16 + slot.y, 0x66ff6666);
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 100);
        graphics.renderItem(slot.getItem(), slot.x, slot.y);
        graphics.renderItemDecorations(Minecraft.getInstance().font, slot.getItem(), slot.x, slot.y);
        graphics.pose().popPose();
        ci.cancel();
    }
}
