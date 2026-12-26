/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.config;

import portb.biggerstacks.longstack.StackSizes;
import portb.biggerstacks.util.ItemStackSizeHelper;
import portb.configlib.xml.Rule;
import portb.configlib.xml.RuleSet;

public class StackSizeRules {
   public static volatile int maxRegisteredItemStackSize = 64;
   private static volatile RuleSet ruleSet;
   private static volatile int maxRuleStackSize = 64;

   public static RuleSet getRuleSet() {
      return ruleSet;
   }

   public static void setRuleSet(RuleSet ruleSet) {
      int max = 64;
      if (ruleSet != null && ruleSet.getRuleList() != null) {
         for (Rule rule : ruleSet.getRuleList()) {
            max = Math.max(max, StackSizes.visible(rule.getStackSize()));
         }
      }

      StackSizeRules.maxRuleStackSize = max;
      StackSizeRules.ruleSet = ruleSet;
      ItemStackSizeHelper.resetCache();
   }

   /** The largest stack size that int code sees; larger rules count as {@link portb.biggerstacks.longstack.LongStacks#WINDOW}. */
   public static int getMaxStackSize() {
      return ruleSet != null ? Math.max(maxRuleStackSize, maxRegisteredItemStackSize) : maxRegisteredItemStackSize;
   }
}
