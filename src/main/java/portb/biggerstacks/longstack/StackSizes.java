/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import com.thoughtworks.xstream.converters.ConversionException;
import com.thoughtworks.xstream.converters.SingleValueConverter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import portb.configlib.ConfigLib;
import portb.configlib.template.TemplateOptions;
import portb.configlib.xml.Rule;

/**
 * Stack sizes past the int range inside upstream's config library, whose fields are ints. A size up to the window is
 * stored as it is; a larger one as a negative code that stands for it in this process. Files and packets always hold
 * the real number.
 */
public final class StackSizes {
    private static final List<Long> LARGE = new ArrayList<>();
    private static final Map<Long, Integer> LARGE_INDEX = new HashMap<>();

    private StackSizes() {
    }

    public static synchronized int encode(long size) {
        if (size <= LongStacks.WINDOW) {
            return (int) size;
        }
        Integer existing = LARGE_INDEX.get(size);
        if (existing != null) {
            return -existing - 1;
        }
        int index = LARGE.size();
        LARGE.add(size);
        LARGE_INDEX.put(size, index);
        return -index - 1;
    }

    public static synchronized long decode(int stored) {
        if (stored >= 0) {
            return stored;
        }
        int index = -stored - 1;
        return index >= 0 && index < LARGE.size() ? LARGE.get(index) : LongStacks.WINDOW;
    }

    /** What int code sees of a stored size. */
    public static int visible(int stored) {
        return stored >= 0 ? stored : LongStacks.WINDOW;
    }

    /** Makes the rules file and the rules packet accept and write long sizes. Call before any ruleset is read. */
    public static void install() {
        ConfigLib.xStream().registerLocalConverter(Rule.class, "stackSize", new Converter());
        ConfigLib.prettyXStream().registerLocalConverter(Rule.class, "stackSize", new Converter());
    }

    public static TemplateOptions templateOptions(long normal, long potions, long enchantedBooks) {
        return new TemplateOptions(encode(normal), encode(potions), encode(enchantedBooks));
    }

    private static final class Converter implements SingleValueConverter {
        @Override
        public String toString(Object stored) {
            return Long.toString(decode((Integer) stored));
        }

        @Override
        public Object fromString(String text) {
            OptionalLong size = LongAmounts.parse(text);
            if (size.isEmpty()) {
                throw new ConversionException(text + " is not a stack size (1 to " + Long.MAX_VALUE + ", or 2^n)");
            }
            return encode(size.getAsLong());
        }

        @Override
        @SuppressWarnings("rawtypes")
        public boolean canConvert(Class type) {
            return type == int.class || type == Integer.class;
        }
    }
}
