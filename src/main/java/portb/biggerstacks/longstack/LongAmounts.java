/*
 * Part of Bigger Stacks Long, an unofficial fork of Bigger Stacks by PORTB.
 *
 * Licensed under GNU LGPL v3
 * https://www.gnu.org/licenses/lgpl-3.0.txt
 */

package portb.biggerstacks.longstack;

import java.math.BigInteger;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Amounts as people type them: {@code 5000}, {@code 5,000}, {@code 2^40} or {@code max}. */
public final class LongAmounts {
    private static final Pattern POWER = Pattern.compile("(\\d{1,19})\\^(\\d{1,3})");
    private static final Pattern NUMBER = Pattern.compile("\\d{1,40}");
    private static final BigInteger MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private static final String[] UNITS = {"K", "M", "B", "T", "Qa", "Qi"};

    private LongAmounts() {
    }

    /** The amount, at most {@link Long#MAX_VALUE}; empty if the text is not a positive amount. */
    public static OptionalLong parse(String text) {
        String plain = text.replaceAll("[,_\\s]", "");
        if (plain.equalsIgnoreCase("max")) {
            return OptionalLong.of(Long.MAX_VALUE);
        }
        BigInteger value;
        Matcher power = POWER.matcher(plain);
        if (power.matches()) {
            value = new BigInteger(power.group(1)).pow(Integer.parseInt(power.group(2)));
        } else if (NUMBER.matcher(plain).matches()) {
            value = new BigInteger(plain);
        } else {
            return OptionalLong.empty();
        }
        return value.signum() > 0 ? OptionalLong.of(value.min(MAX).longValue()) : OptionalLong.empty();
    }

    /**
     * A count for an item slot, all of similar width: {@code 999}, {@code 1.5K}, {@code 54T}, {@code 9.2Qi}.
     * Rounds down, so that it never shows more than there is.
     */
    public static String shorten(long count) {
        if (count < 1000) {
            return Long.toString(count);
        }
        int unit = -1;
        long size = 1;
        while (count / size >= 1000) {
            size *= 1000;
            unit++;
        }
        long whole = count / size;
        if (unit == 4 && whole >= 100) {
            // "999Qa" is the only one too wide for a slot.
            return "0." + whole / 100 + UNITS[5];
        }
        long tenth = count % size / (size / 10);
        return whole + (whole < 10 && tenth > 0 ? "." + tenth : "") + UNITS[unit];
    }
}
