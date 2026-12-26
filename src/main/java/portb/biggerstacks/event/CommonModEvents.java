/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.event;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import portb.biggerstacks.net.PacketHandler;

@EventBusSubscriber(
   modid = "biggerstacks",
   bus = Bus.MOD
)
public class CommonModEvents {
   @SubscribeEvent
   public static void serverStarting(FMLCommonSetupEvent event) {
      PacketHandler.register();
   }
}
