/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.event;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import portb.biggerstacks.Constants;
import portb.biggerstacks.config.StackSizeRules;
import portb.biggerstacks.net.ClientboundRulesUpdatePacket;
import portb.biggerstacks.net.PacketHandler;
import portb.configlib.ConfigFileWatcher;
import portb.configlib.ConfigLib;
import portb.configlib.xml.RuleSet;

public class ServerLifecycleHandler {
   private final ConfigFileWatcher watcher = new ConfigFileWatcher(Constants.RULESET_FILE);
   private boolean stopped = false;

   public ServerLifecycleHandler() {
      StackSizeRules.setRuleSet(ConfigLib.readRuleset(Constants.RULESET_FILE));
      this.watcher.setOnUpdateAction(this::notifyClientsOfConfigChange);
      this.watcher.start();
   }

   private void notifyClientsOfConfigChange(RuleSet ruleSet) {
      Runnable update = () -> {
         StackSizeRules.setRuleSet(ruleSet);
         PacketHandler.INSTANCE.send(PacketDistributor.ALL.noArg(), new ClientboundRulesUpdatePacket(ruleSet));
      };
      MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
      if (server != null) {
         server.execute(update);
      } else {
         update.run();
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public void serverStopping(ServerStoppingEvent event) {
      if (!this.stopped) {
         this.watcher.stop();
         this.stopped = true;
      }
   }

   public void ensureStopped() {
      if (!this.stopped) {
         this.watcher.stop();
         this.stopped = true;
      }
   }
}
