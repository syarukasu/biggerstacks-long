/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.config;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.fml.loading.FMLEnvironment;

public class ServerConfig {
   public static final ServerConfig SERVER_INSTANCE = new ServerConfig(true);
   public static final ServerConfig LOCAL_INSTANCE = new ServerConfig(false);
   public final ForgeConfigSpec SPEC;
   public final BooleanValue increaseTransferRate;

   ServerConfig(boolean isOnlyForDedicatedServer) {
      Builder builder = new Builder();
      if (isOnlyForDedicatedServer && FMLEnvironment.dist.isClient()) {
         builder.comment("IGNORE THIS CONFIG FILE!!!!", "IGNORE THIS CONFIG FILE!!!!", "IGNORE THIS CONFIG FILE!!!!", "IT IS ONLY USED WHEN HOSTING ON LAN");
      }

      builder.push("biggerstacks");
      this.increaseTransferRate = builder.comment(
            "Whether to increase max transfer rate of some mods to the new stack limit/t.",
            "E.g. if max stack limit is 1000, it will become 1000 items per tick (where applicable)."
         )
         .define("Increase transfer rate", true);
      builder.pop();
      this.SPEC = builder.build();
   }

   public static ServerConfig get() {
      return !FMLEnvironment.dist.isDedicatedServer() && Minecraft.getInstance().hasSingleplayerServer() ? LOCAL_INSTANCE : SERVER_INSTANCE;
   }
}
