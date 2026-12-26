/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.net;

import net.minecraft.network.FriendlyByteBuf;
import portb.biggerstacks.longstack.StackSizes;
import portb.configlib.template.TemplateOptions;

public class GenericTemplateOptionsPacket extends TemplateOptions {
   public GenericTemplateOptionsPacket(long normalStackLimit, long potionsStackLimit, long enchantedBooksStackLimit) {
      super(StackSizes.encode(normalStackLimit), StackSizes.encode(potionsStackLimit), StackSizes.encode(enchantedBooksStackLimit));
   }

   public GenericTemplateOptionsPacket(FriendlyByteBuf buf) {
      this(buf.readLong(), buf.readLong(), buf.readLong());
   }

   public void encode(FriendlyByteBuf buf) {
      buf.writeLong(StackSizes.decode(this.getNormalStackLimit()));
      buf.writeLong(StackSizes.decode(this.getPotionStackLimit()));
      buf.writeLong(StackSizes.decode(this.getEnchBookLimit()));
   }
}
