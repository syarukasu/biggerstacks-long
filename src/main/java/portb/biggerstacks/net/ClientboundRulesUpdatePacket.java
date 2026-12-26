/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.net;

import net.minecraft.network.FriendlyByteBuf;
import portb.configlib.xml.RuleSet;

public record ClientboundRulesUpdatePacket(RuleSet rules) {
   public ClientboundRulesUpdatePacket(FriendlyByteBuf buf) {
      this(RuleSet.fromBytes(buf.readByteArray()));
   }

   public void encode(FriendlyByteBuf buf) {
      buf.writeByteArray(this.rules.toBytes());
   }
}
