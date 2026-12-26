/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import portb.biggerstacks.config.ClientConfig;
import portb.biggerstacks.longstack.LongAmounts;
import portb.biggerstacks.longstack.LongStacks;

@Mixin({GuiGraphics.class})
public abstract class ItemRendererMixin {
   /** Shortened counts are at most this wide, apart from a pixel or two. */
   private static final float LARGEST_SCALE = 2.0F / 3.0F;

   private static String getStringForBigStackCount(long count) {
      // More digits than that are too small to read.
      return count >= 1_000_000 || ClientConfig.enableNumberShortening.get() ? LongAmounts.shorten(count) : String.valueOf(count);
   }

   /** One size for every count, whatever its digits: the largest that fits and keeps the font's pixels even. */
   private static float getCountScale() {
      double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
      double pixels = Math.floor(guiScale * LARGEST_SCALE);
      return pixels < 1.0 ? LARGEST_SCALE : (float)(pixels / guiScale);
   }

   private static float calculateStringScale(Font font, String countString) {
      // Only text that is not shortened, that is with the shortening turned off or from another mod, has to shrink.
      int width = font.width(countString);
      return width * LARGEST_SCALE <= 18.0F ? getCountScale() : Math.min(getCountScale(), 16.0F / width);
   }

   @Redirect(
      method = {"renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"
      )
   )
   private void doNothing1(PoseStack instance, float p_254202_, float p_253782_, float p_254238_) {
   }

   @Redirect(
      method = {"renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"
      )
   )
   private int doNothing2(GuiGraphics instance, Font p_283343_, String p_281896_, int p_283569_, int p_283418_, int p_281560_, boolean p_282130_) {
      return 0;
   }

   @Inject(
      method = {"renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"
      )}
   )
   private void renderText(Font font, ItemStack itemStack, int x, int y, String alternateCount, CallbackInfo ci) {
      PoseStack poseStack = ((GuiGraphics)(Object)this).pose();
      String text = alternateCount == null ? getStringForBigStackCount(LongStacks.total(itemStack)) : alternateCount;
      float scale = calculateStringScale(font, text);
      float inverseScale = 1.0F / scale;
      float xTransform = (float)(x + 16) * inverseScale - (float)font.width(text) + 1.0F;
      float yTransform = (float)(y + 16) * inverseScale - 9.0F + 2.0F;
      poseStack.scale(scale, scale, 1.0F);
      poseStack.translate(xTransform, yTransform, 200.0F);
      BufferSource bufferSource = MultiBufferSource.immediate(Tesselator.getInstance().getBuilder());
      font.drawInBatch(text, 0.0F, 0.0F, 16777215, true, poseStack.last().pose(), bufferSource, DisplayMode.NORMAL, 0, 15728880);
      poseStack.translate(-xTransform, -yTransform, 0.0F);
      bufferSource.endBatch();
   }
}
