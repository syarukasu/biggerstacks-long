/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.net;

import net.minecraft.network.FriendlyByteBuf;

public class ClientboundConfigureScreenOpenPacket extends GenericTemplateOptionsPacket {
   private final boolean isAlreadyUsingCustomFile;

   public ClientboundConfigureScreenOpenPacket(boolean hasExistingCustomFile, long normalStackLimit, long potionsStackLimit, long enchantedBooksStackLimit) {
      super(normalStackLimit, potionsStackLimit, enchantedBooksStackLimit);
      this.isAlreadyUsingCustomFile = hasExistingCustomFile;
   }

   public ClientboundConfigureScreenOpenPacket(FriendlyByteBuf buf) {
      super(buf);
      this.isAlreadyUsingCustomFile = buf.readBoolean();
   }

   @Override
   public void encode(FriendlyByteBuf buf) {
      super.encode(buf);
      buf.writeBoolean(this.isAlreadyUsingCustomFile);
   }

   public boolean isAlreadyUsingCustomFile() {
      return this.isAlreadyUsingCustomFile;
   }
}
