/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.gui;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.components.Button.Builder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import portb.biggerstacks.Constants;
import portb.biggerstacks.longstack.LongAmounts;
import portb.biggerstacks.longstack.StackSizes;
import portb.biggerstacks.net.ClientboundConfigureScreenOpenPacket;
import portb.biggerstacks.net.PacketHandler;
import portb.biggerstacks.net.ServerboundCreateConfigTemplatePacket;
import portb.configlib.template.TemplateOptions;

@OnlyIn(Dist.CLIENT)
public class ConfigureScreen extends Screen {
   private static final int WIDTH = 260;
   private static final int HEIGHT = 180;
   private final TemplateOptions previousOptions;
   private final boolean isAlreadyUsingCustomFile;
   private MultiLineLabel OVERWRITE_WARNING_LABEL;
   private EditBox potionsBox;
   private EditBox enchBooksBox;
   private EditBox normalItemsBox;
   private Button confirmButton;

   protected ConfigureScreen(ClientboundConfigureScreenOpenPacket options) {
      super(Component.literal("Configure stack size"));
      this.previousOptions = options;
      this.isAlreadyUsingCustomFile = options.isAlreadyUsingCustomFile();
   }

   public static void open(ClientboundConfigureScreenOpenPacket packet) {
      Minecraft.getInstance().setScreen(new ConfigureScreen(packet));
   }

   private static boolean isEditBoxInputValid(String inputString) {
      return LongAmounts.parse(inputString).isPresent();
   }

   private static long getStackSize(EditBox editBox) {
      return LongAmounts.parse(editBox.getValue()).orElseThrow();
   }

   @Override
   protected void init() {
      int relX = (this.width - WIDTH) / 2;
      int relY = (this.height - HEIGHT) / 2;
      int editBoxStartX = 120;
      int editBoxStartY = 30;
      this.OVERWRITE_WARNING_LABEL = MultiLineLabel.create(
         this.font, Component.translatable("biggerstacks.overwrite.warn").withStyle(Style.EMPTY.withColor(16755370)), WIDTH - 20
      );
      this.normalItemsBox = new EditBoxWithADifferentBorderColour(
         this.font, relX + editBoxStartX, relY + editBoxStartY, 122, 20, Component.translatable("biggerstacks.normalbox.alt")
      );
      this.potionsBox = new EditBoxWithADifferentBorderColour(
         this.font, relX + editBoxStartX, relY + editBoxStartY + 30, 122, 20, Component.translatable("biggerstacks.potsbox.alt")
      );
      this.enchBooksBox = new EditBoxWithADifferentBorderColour(
         this.font, relX + editBoxStartX, relY + editBoxStartY + 60, 122, 20, Component.translatable("biggerstacks.enchbox.alt")
      );
      this.enchBooksBox.setValue(String.valueOf(StackSizes.decode(this.previousOptions.getEnchBookLimit())));
      this.potionsBox.setValue(String.valueOf(StackSizes.decode(this.previousOptions.getPotionStackLimit())));
      this.normalItemsBox.setValue(String.valueOf(StackSizes.decode(this.previousOptions.getNormalStackLimit())));
      this.enchBooksBox.setResponder(this.verifyInputBoxNumber(this.enchBooksBox));
      this.potionsBox.setResponder(this.verifyInputBoxNumber(this.potionsBox));
      this.normalItemsBox.setResponder(this.verifyInputBoxNumber(this.normalItemsBox));
      this.confirmButton = new Builder(Component.translatable("biggerstacks.save"), this::onConfirmButtonClicked)
         .bounds(relX + (WIDTH - 80) / 2, relY + HEIGHT - 30, 80, 20)
         .build();
      this.addRenderableWidget(this.normalItemsBox);
      this.addRenderableWidget(this.potionsBox);
      this.addRenderableWidget(this.enchBooksBox);
      this.addRenderableWidget(this.confirmButton);
      super.init();
   }

   @Override
   public void render(@NotNull GuiGraphics graphics, int pMouseX, int pMouseY, float pPartialTick) {
      this.renderBackground(graphics);
      int relX = (this.width - WIDTH) / 2;
      int relY = (this.height - HEIGHT) / 2;
      graphics.drawCenteredString(this.font, Component.translatable("biggerstacks.config.title"), this.width / 2, relY + 10, 16777215);
      int centreOffset = (20 - 9) / 2;
      int labelStartX = 20;
      int labelStartY = 30;
      graphics.drawString(this.font, Component.translatable("biggerstacks.normalbox.label"), relX + labelStartX, centreOffset + relY + labelStartY, 16777215);
      graphics.drawString(this.font, Component.translatable("biggerstacks.potsbox.label"), relX + labelStartX, centreOffset + relY + labelStartY + 30, 16777215);
      graphics.drawString(this.font, Component.translatable("biggerstacks.enchbox.label"), relX + labelStartX, centreOffset + relY + labelStartY + 60, 16777215);
      graphics.drawCenteredString(this.font, Component.translatable("biggerstacks.range.hint"), this.width / 2, relY + 114, 16777215);
      if (this.isAlreadyUsingCustomFile) {
         this.OVERWRITE_WARNING_LABEL.renderCentered(graphics, this.width / 2, relY + 126);
      }

      super.render(graphics, pMouseX, pMouseY, pPartialTick);
   }

   @Override
   public void renderBackground(GuiGraphics graphics) {
      int relX = (this.width - WIDTH) / 2;
      int relY = (this.height - HEIGHT) / 2;
      graphics.blitWithBorder(Constants.CONFIG_GUI_BG, relX, relY, 0, 0, WIDTH, HEIGHT, 256, 256, 4);
   }

   private void onConfirmButtonClicked(Button button) {
      if (this.isStateValid()) {
         this.submit();
      }
   }

   @Override
   public boolean keyPressed(int pKeyCode, int pScanCode, int pModifiers) {
      if (pKeyCode == 257 && this.isStateValid()) {
         this.submit();
         return true;
      } else {
         return super.keyPressed(pKeyCode, pScanCode, pModifiers);
      }
   }

   private boolean isStateValid() {
      return isEditBoxInputValid(this.normalItemsBox.getValue())
         && isEditBoxInputValid(this.enchBooksBox.getValue())
         && isEditBoxInputValid(this.potionsBox.getValue());
   }

   private void submit() {
      PacketHandler.INSTANCE
         .sendToServer(
            new ServerboundCreateConfigTemplatePacket(
               getStackSize(this.normalItemsBox), getStackSize(this.potionsBox), getStackSize(this.enchBooksBox)
            )
         );
      Minecraft.getInstance().setScreen(null);
   }

   @Override
   public boolean isPauseScreen() {
      return true;
   }

   private Consumer<String> verifyInputBoxNumber(EditBox editBox) {
      return inputString -> {
         if (isEditBoxInputValid(inputString)) {
            editBox.setTextColor(16777215);
            this.confirmButton.active = true;
         } else {
            editBox.setTextColor(16711680);
            this.confirmButton.active = false;
         }
      };
   }
}
