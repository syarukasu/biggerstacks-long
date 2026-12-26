/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import java.math.BigDecimal;
import java.math.MathContext;
import java.text.DecimalFormat;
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
import portb.biggerstacks.longstack.LongStacks;

@Mixin({GuiGraphics.class})
public abstract class ItemRendererMixin {
   private static final DecimalFormat QUINTILLION_FORMAT = new DecimalFormat("#.##'Qi'");
   private static final DecimalFormat QUADRILLION_FORMAT = new DecimalFormat("#.##'Qa'");
   private static final DecimalFormat TRILLION_FORMAT = new DecimalFormat("#.##T");
   private static final DecimalFormat BILLION_FORMAT = new DecimalFormat("#.##B");
   private static final DecimalFormat MILLION_FORMAT = new DecimalFormat("#.##M");
   private static final DecimalFormat THOUSAND_FORMAT = new DecimalFormat("#.##K");

   private static String getStringForBigStackCount(long count) {
      if (ClientConfig.enableNumberShortening.get()) {
         BigDecimal decimal = new BigDecimal(count).round(new MathContext(3));
         double value = decimal.doubleValue();
         if (value >= 1.0E18) {
            return QUINTILLION_FORMAT.format(value / 1.0E18);
         }

         if (value >= 1.0E15) {
            return QUADRILLION_FORMAT.format(value / 1.0E15);
         }

         if (value >= 1.0E12) {
            return TRILLION_FORMAT.format(value / 1.0E12);
         }

         if (value >= 1.0E9) {
            return BILLION_FORMAT.format(value / 1.0E9);
         }

         if (value >= 1000000.0) {
            return MILLION_FORMAT.format(value / 1000000.0);
         }

         if (value > 1000.0) {
            return THOUSAND_FORMAT.format(value / 1000.0);
         }
      }

      return String.valueOf(count);
   }

   private static double calculateStringScale(Font font, String countString) {
      int width = font.width(countString);
      return width < 16 ? 1.0 : 16.0 / (double)width;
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
      float scale = (float)calculateStringScale(font, text);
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
