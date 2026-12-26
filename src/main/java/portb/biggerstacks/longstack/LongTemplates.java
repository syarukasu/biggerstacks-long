/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import portb.configlib.template.ConfigTemplate;
import portb.configlib.template.TemplateOptions;

/** The rules file that {@code /biggerstacks quicksetup} writes, whose header repeats the three sizes. */
public final class LongTemplates {
    private static final String GENERATED = "This file was generated automatically";
    private static final Pattern SIZES = Pattern.compile("\\[\\[(\\d+) (\\d+) (\\d+)]]");
    private static final Pattern STORED_SIZES = Pattern.compile("\\[\\[-?\\d+ -?\\d+ -?\\d+]]");

    private LongTemplates() {
    }

    public static String toXML(ConfigTemplate template) {
        String sizes = "[[" + StackSizes.decode(template.getNormalStackLimit())
                + " " + StackSizes.decode(template.getPotionStackLimit())
                + " " + StackSizes.decode(template.getEnchBookLimit()) + "]]";
        return STORED_SIZES.matcher(template.toXML()).replaceFirst(Matcher.quoteReplacement(sizes));
    }

    public static TemplateOptions readParameters(String file) {
        Matcher sizes = SIZES.matcher(file);
        if (!file.contains(GENERATED) || !sizes.find()) {
            throw new IllegalArgumentException("Not a template file");
        }
        return StackSizes.templateOptions(size(sizes.group(1)), size(sizes.group(2)), size(sizes.group(3)));
    }

    private static long size(String text) {
        return LongAmounts.parse(text).orElseThrow(() -> new IllegalArgumentException("Not a stack size: " + text));
    }
}
