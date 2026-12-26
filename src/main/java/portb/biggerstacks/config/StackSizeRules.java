/*
 * Copyright (c) PORTB 2023-2026
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.config;

import portb.biggerstacks.util.ItemStackSizeHelper;
import portb.configlib.xml.RuleSet;

public class StackSizeRules {
   public static int maxRegisteredItemStackSize = 64;
   private static RuleSet ruleSet;

   public static RuleSet getRuleSet() {
      return ruleSet;
   }

   public static void setRuleSet(RuleSet ruleSet) {
      StackSizeRules.ruleSet = ruleSet;
      ItemStackSizeHelper.resetCache();
   }

   public static int getMaxStackSize() {
      return ruleSet != null ? Math.max(ruleSet.getMaxStacksize(), maxRegisteredItemStackSize) : maxRegisteredItemStackSize;
   }
}
