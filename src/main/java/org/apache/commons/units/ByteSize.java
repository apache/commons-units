/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.commons.units;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable, signed count of bytes.
 *
 * <p>
 * A {@code ByteSize} can represent a file size, a memory limit, or a change in storage usage. For example, a decrease from 5 MiB to 3 MiB is a change of
 * -2 MiB. Each instance stores only the byte count and can be shared safely between threads.
 * Use {@link BitSize} for quantities that can include a partial byte.
 * </p>
 *
 * <h2>Creating a byte size</h2>
 *
 * <p>
 * Use {@link #ofBytes(long)} for a byte count, {@link #of(long, ByteUnit)} for a whole number of units, or {@link #parse(CharSequence)} for text.
 * You can also start with the unit and call {@link ByteUnit#of(long)}, as in {@code ByteUnit.MEBIBYTES.of(256)}. {@link #ZERO} represents zero bytes.
 * </p>
 *
 * <h3>Kilo and kibi</h3>
 *
 * <ul>
 * <li><strong>Kilo</strong> ({@code k}) is the decimal prefix for 10<sup>3</sup>. One {@link ByteUnit#KILOBYTES kilobyte} ({@code 1 kB}) is 1,000 bytes.</li>
 * <li><strong>Kibi</strong> ({@code Ki}) is the binary prefix for 2<sup>10</sup>. One {@link ByteUnit#KIBIBYTES kibibyte} ({@code 1 KiB}) is 1,024 bytes.</li>
 * </ul>
 *
 * <p>
 * One kibibyte is 24 bytes larger than one kilobyte. The parser accepts {@code kB} and {@code KiB} and rejects the ambiguous spelling {@code KB}.
 * The lowercase {@code i} identifies a binary prefix in larger units too, as in {@code MiB} (mebibytes) and {@code GiB} (gibibytes).
 * See {@link ByteUnit} for the complete table of units, symbols, and byte counts.
 * </p>
 *
 * <pre>{@code
 * ByteSize.of(2, ByteUnit.KILOBYTES).toBytes();  // 2000
 * ByteSize.of(2, ByteUnit.KIBIBYTES).toBytes();  // 2048
 * ByteSize.parse("1 MB").toBytes();              // 1000000
 * ByteSize.parse("1 MiB").toBytes();             // 1048576
 * }</pre>
 *
 * <h2>Comparing sizes and checking limits</h2>
 *
 * <p>
 * For two {@code ByteSize} values, equality, hashing, and natural ordering depend only on the signed byte count.
 * For example, 1,024 bytes and 1 KiB are equal and have the same hash code.
 * Use {@link #compareTo(ByteSize)} to check a limit at byte precision. Rounding both sizes down to whole kibibytes can hide a difference of one byte.
 * </p>
 *
 * <pre>{@code
 * ByteSize limit = ByteSize.parse("1 KiB");
 * ByteSize actual = ByteSize.ofBytes(1025);
 * limit.equals(ByteSize.ofBytes(1024));                // true
 * boolean exceedsLimit = actual.compareTo(limit) > 0;  // true
 * actual.to(ByteUnit.KIBIBYTES, RoundingMode.FLOOR);   // 1
 * }</pre>
 *
 * <p>
 * A {@code ByteSize} and a {@link BitSize} are never equal. To compare them exactly, use {@link BitSize#toByteSizeExact()}
 * if the bit count is a multiple of eight, or {@link BitSize#from(ByteSize)} if the byte count multiplied by eight fits in a {@code long}.
 * </p>
 *
 * <h2>Arithmetic</h2>
 *
 * <p>
 * Use {@link #plus(ByteSize)} and {@link #minus(ByteSize)} to add and subtract sizes with overflow checks.
 * Dividing one {@code ByteSize} by another gives a unitless {@code long} count. Use {@link #dividedByExact(ByteSize)}
 * for an exact integer quotient or {@link #dividedBy(ByteSize, RoundingMode)} to choose how to round.
 * </p>
 *
 * <pre>{@code
 * ByteSize header = ByteSize.ofBytes(512);
 * ByteSize payload = ByteUnit.KIBIBYTES.of(1);
 * ByteSize total = header.plus(payload);
 * ByteSize record = ByteSize.ofBytes(512);
 * total.toBytes();                      // 1536
 * total.minus(header).equals(payload);  // true
 * total.dividedByExact(record);         // 3
 * }</pre>
 *
 * <h2>Choosing a conversion</h2>
 *
 * <ul>
 * <li>Use {@link #toBytes()} for a {@code long} byte count or {@link #toBytesIntExact()} for an {@code int} byte count, such as a buffer length.</li>
 * <li>Use {@link #to(ByteUnit, RoundingMode)} or {@link #toInt(ByteUnit, RoundingMode)} to round a partial unit.
 * Both methods require an explicit {@link RoundingMode java.math.RoundingMode}.</li>
 * <li>Use {@link #toExact(ByteUnit)} for a {@code long} or {@link #toIntExact(ByteUnit)} for an {@code int} when the result must preserve every byte,
 * as with a memory limit expressed in whole kibibytes. Use {@link #isMultipleOf(ByteUnit)} to check divisibility before converting.</li>
 * <li>Use {@link #toBigDecimal(ByteUnit)} to preserve the fractional part of a unit.</li>
 * </ul>
 *
 * <p>
 * Exact integer conversions throw {@link ArithmeticException} if the result would discard bytes or exceed the range of the return type.
 * The range check applies to the count in the requested unit. For example, 2 GiB fits in an {@code int} as 2048 MiB but exceeds the range in bytes.
 * </p>
 *
 * <pre>{@code
 * ByteSize buffer = ByteSize.ofBytes(1536);
 * buffer.toBytesIntExact();                                // 1536
 * buffer.to(ByteUnit.KIBIBYTES, RoundingMode.FLOOR);       // 1
 * buffer.toInt(ByteUnit.KIBIBYTES, RoundingMode.CEILING);  // 2
 * buffer.toBigDecimal(ByteUnit.KIBIBYTES).toPlainString(); // "1.5"
 * buffer.isMultipleOf(ByteUnit.KIBIBYTES);                 // false
 * buffer.toExact(ByteUnit.KIBIBYTES);                      // throws ArithmeticException
 * }</pre>
 *
 * <p>
 * {@link RoundingMode#DOWN} truncates toward zero. {@link RoundingMode#FLOOR} rounds toward negative infinity.
 * With {@code DOWN}, a size smaller in magnitude than one target unit converts to zero regardless of its sign.
 * Use {@link #isNegative()}, {@link #isZero()}, or {@link #isPositive()} on the original size to check the sign at byte precision.
 * </p>
 *
 * <pre>{@code
 * ByteSize change = ByteSize.ofBytes(-1500);
 * change.to(ByteUnit.KILOBYTES, RoundingMode.DOWN);   // -1
 * change.to(ByteUnit.KILOBYTES, RoundingMode.FLOOR);  // -2
 * change.to(ByteUnit.MEBIBYTES, RoundingMode.DOWN);   // 0
 * change.isNegative();                                // true
 * change.isZero();                                    // false
 * change.toBytes();                                   // -1500
 * }</pre>
 *
 * <h2>Parsing and formatting</h2>
 *
 * <p>
 * {@link #parse(CharSequence)} accepts a signed decimal amount and an optional unit. The default unit is bytes.
 * A fractional amount is valid only if it represents a whole number of bytes. For example, {@code "1.5 MiB"} and {@code "1536 KiB"}
 * both represent 1,572,864 bytes. Parsing {@code "1.5 B"} throws {@link ArithmeticException} because parsing never rounds.
 * </p>
 *
 * <p>
 * A unit can be a case-sensitive symbol or enum constant name, either adjacent to the amount or separated by one ASCII space.
 * For example, {@code "2KiB"}, {@code "2 KiB"}, and {@code "2 KIBIBYTES"} are equivalent.
 * </p>
 *
 * <p>
 * {@link #toString()} always writes the byte count followed immediately by {@code B}.
 * For a nonzero size, {@link #toBinaryUnitString()} chooses the largest binary unit that divides the byte count exactly.
 * {@link #toDecimalUnitString()} does the same for decimal units. Both return {@code "0 B"} for zero.
 * All three formats use ASCII decimal digits without leading zeros. Only negative amounts have a sign ({@code -}).
 * The text is independent of the locale and parses back to the same size. The original unit and spelling are discarded.
 * </p>
 *
 * <pre>{@code
 * ByteSize size = ByteSize.parse("+0128 kB");
 * size.toString();                                          // "128000B"
 * size.toBinaryUnitString();                                // "125 KiB"
 * size.toDecimalUnitString();                               // "128 kB"
 * ByteSize.parse(size.toBinaryUnitString()).equals(size);   // true
 * ByteSize.parse(size.toDecimalUnitString()).equals(size);  // true
 * }</pre>
 *
 * <h2>Range and overflow</h2>
 *
 * <p>
 * The byte count ranges from {@link Long#MIN_VALUE} to {@link Long#MAX_VALUE}, inclusive. For input without a decimal point,
 * {@link #parse(CharSequence)} first reads the amount as a {@code long}. Once the amount is parsed, conversion to bytes
 * throws {@link ArithmeticException} on overflow, just as {@link #of(long, ByteUnit)} and {@link ByteUnit#of(long)} do.
 * For example, -8 EiB is exactly {@code Long.MIN_VALUE} bytes, while 8 EiB exceeds {@code Long.MAX_VALUE} by one byte.
 * </p>
 *
 * @since 1.0.0
 * @see BitSize
 * @see ByteUnit
 */
public final class ByteSize implements Comparable<ByteSize>, Serializable {

    /**
     * A size of zero bytes.
     */
    public static final ByteSize ZERO = new ByteSize(0);

    private static final long serialVersionUID = 1L;

    /** Binary multiples of a byte, in increasing order. */
    private static final ByteUnit[] BINARY_UNITS = {ByteUnit.KIBIBYTES, ByteUnit.MEBIBYTES, ByteUnit.GIBIBYTES, ByteUnit.TEBIBYTES,
        ByteUnit.PEBIBYTES, ByteUnit.EXBIBYTES};

    /** Decimal multiples of a byte, in increasing order. */
    private static final ByteUnit[] DECIMAL_UNITS = {ByteUnit.KILOBYTES, ByteUnit.MEGABYTES, ByteUnit.GIGABYTES, ByteUnit.TERABYTES,
        ByteUnit.PETABYTES, ByteUnit.EXABYTES};

    /**
     * A signed integer part, optional fractional digits, and optional unit name or symbol.
     * Match leading zeros and fractional digits possessively to avoid backtracking through long runs of digits.
     */
    private static final Pattern PARSE_PATTERN = Pattern.compile("([+-]?(?:0++|0*+[1-9][0-9]{0,18}))(?:\\.([0-9]++))?(?: ?([a-zA-Z]{1,9}))?");

    /**
     * Divides two signed counts for size arithmetic and unit conversions.
     *
     * @param count The dividend in bits or bytes.
     * @param divisor The divisor in the same unit.
     * @param roundingMode How to round the quotient, not null.
     * @return The rounded quotient.
     * @throws ArithmeticException if the divisor is zero, the quotient overflows a {@code long}, or rounding is necessary and the mode is
     *         {@link RoundingMode#UNNECESSARY}.
     * @throws NullPointerException if {@code roundingMode} is null.
     */
    static long divide(final long count, final long divisor, final RoundingMode roundingMode) {
        Objects.requireNonNull(roundingMode, "roundingMode");
        // The only integer division that overflows a long. Java would silently return Long.MIN_VALUE.
        if (count == Long.MIN_VALUE && divisor == -1) {
            throw new ArithmeticException("long overflow");
        }
        final long whole = count / divisor;
        final long remainder = count % divisor;
        if (remainder == 0) {
            return whole;
        }
        // The truncated quotient can be zero, so determine the sign from the operands.
        final boolean negative = (count < 0) != (divisor < 0);
        final long awayFromZero = whole + (negative ? -1 : 1);
        // Compare distances without doubling the remainder or taking the absolute value of Long.MIN_VALUE.
        // The nonzero remainder is strictly smaller in magnitude than the divisor.
        final long magnitude = Math.abs(remainder);
        final long distance = divisor > 0 ? divisor - magnitude : -(divisor + magnitude);
        switch (roundingMode) {
        case DOWN:
            return whole;
        case UP:
            return awayFromZero;
        case CEILING:
            return negative ? whole : awayFromZero;
        case FLOOR:
            return negative ? awayFromZero : whole;
        case HALF_DOWN:
            return magnitude > distance ? awayFromZero : whole;
        case HALF_EVEN:
            if (magnitude == distance) {
                return whole % 2 == 0 ? whole : awayFromZero;
            }
            return magnitude > distance ? awayFromZero : whole;
        case HALF_UP:
            return magnitude >= distance ? awayFromZero : whole;
        case UNNECESSARY:
        default:
            throw new ArithmeticException("Cannot divide " + count + " exactly by " + divisor);
        }
    }

    /**
     * Creates a byte size from an amount in the specified unit.
     *
     * <p>
     * Negative amounts can represent decreases in data usage. For example, {@code of(-2, ByteUnit.MEBIBYTES)} can represent a reduction of 2 MiB.
     * </p>
     *
     * @param amount The amount, positive, zero, or negative.
     * @param unit The unit of the amount, not null.
     * @return The byte size, not null.
     * @throws ArithmeticException if the byte count overflows a {@code long}.
     * @throws NullPointerException if {@code unit} is null.
     * @see ByteUnit#of(long)
     */
    public static ByteSize of(final long amount, final ByteUnit unit) {
        return Objects.requireNonNull(unit, "unit").of(amount);
    }

    /**
     * Creates a byte size from a byte count.
     *
     * <p>
     * Negative byte counts preserve the direction of size differences. For example, {@code ofBytes(-512)} can represent 512 fewer bytes used after an update.
     * </p>
     *
     * @param bytes The byte count, positive, zero, or negative.
     * @return The byte size, not null.
     */
    public static ByteSize ofBytes(final long bytes) {
        return bytes == 0 ? ZERO : new ByteSize(bytes);
    }

    /**
     * Parses a signed decimal amount and an optional unit as a whole number of bytes without rounding.
     *
     * <p>
     * The amount starts with an optional {@code +} or {@code -} followed by one or more ASCII digits. An optional fractional part consists
     * of a period and one or more ASCII digits. The integer part may contain up to 19 digits, excluding leading zeros.
     * The 19-digit limit does not apply to the fractional part. For example, expressing one byte in EiB requires 60 decimal places.
     * Trailing zeros in the fractional part are ignored. Exponents and grouping separators are not accepted.
     * </p>
     *
     * <p>
     * The unit must match a {@link ByteUnit} constant name or {@linkplain ByteUnit#getSymbol() symbol} case-sensitively.
     * It may follow the amount directly or after a single ASCII space ({@code U+0020}). No other whitespace is allowed.
     * An omitted unit means bytes. For example, {@code "1.0"} represents one byte, while parsing {@code "1.5"} throws {@link ArithmeticException}.
     * </p>
     *
     * <p>
     * The result must be an exact whole number of bytes in the {@code long} range. For example, {@code "0.1 kB"} represents
     * exactly 100 bytes, while {@code "0.1 KiB"} represents 102.4 bytes and causes an {@link ArithmeticException}.
     * To read back a value from {@link #toBigDecimal(ByteUnit)}, use {@link BigDecimal#toPlainString()} and append the unit.
     * </p>
     *
     * <p>
     * Without a decimal point, the amount must fit in a {@code long} before unit conversion. For example, the parser throws
     * {@link NumberFormatException} when reading {@code "9223372036854775808"} as an integer and {@link ArithmeticException}
     * when converting {@code "9223372036854775808.0"} to bytes.
     * </p>
     *
     * <p>
     * A negative amount such as {@code "-2 MiB"} can represent a decrease in storage usage. Nonzero amounts retain their sign.
     * All forms of zero, including {@code "-0 KiB"}, return {@link #ZERO}. Use {@link #isNegative()} to reject negative sizes.
     * </p>
     *
     * <pre>{@code
     * ByteSize.parse("42").toBytes();               // 42
     * ByteSize.parse("42 BYTES").toBytes();         // 42
     * ByteSize.parse("2kB").toBytes();              // 2000
     * ByteSize.parse("2 KILOBYTES").toBytes();      // 2000
     * ByteSize.parse("2KiB").toBytes();             // 2048
     * ByteSize.parse("2 KIBIBYTES").toBytes();      // 2048
     * ByteSize.parse("+3 MB").toBytes();            // 3000000
     * ByteSize.parse("-2 MEBIBYTES").toBytes();     // -2097152
     * ByteSize.parse("00042").toBytes();            // 42
     * ByteSize.parse("+0002 kB").toBytes();         // 2000
     * ByteSize.parse("-0002 KIBIBYTES").toBytes();  // -2048
     * ByteSize.parse("-0 KiB").toBytes();           // 0
     * }</pre>
     *
     * <pre>{@code
     * ByteSize.parse("1.5 MiB").toBytes();      // 1572864
     * ByteSize.parse("-0.5KiB").toBytes();      // -512
     * ByteSize.parse("+001.500 kB").toBytes();  // 1500
     * ByteSize.parse("0.1 KiB");                // throws ArithmeticException
     * }</pre>
     *
     * @param text The text to parse, not null.
     * @return The byte size, not null.
     * @throws NullPointerException if {@code text} is null.
     * @throws IllegalArgumentException if the syntax is invalid, the integer part exceeds 19 digits excluding leading zeros, or the unit is unknown.
     * @throws NumberFormatException if an amount without a decimal point meets the digit limit but is outside the {@code long} range.
     * @throws ArithmeticException if converting the amount to bytes would require rounding or overflow a {@code long}.
     * @see #toBigDecimal(ByteUnit)
     * @see #toBinaryUnitString()
     * @see #toDecimalUnitString()
     * @see #toString()
     */
    public static ByteSize parse(final CharSequence text) {
        final String input = Objects.requireNonNull(text, "text").toString();
        final Matcher matcher = PARSE_PATTERN.matcher(input);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid byte size: " + input);
        }
        final String suffix = matcher.group(3);
        final int fractionStart = matcher.start(2);
        if (fractionStart < 0) {
            final long amount = Long.parseLong(matcher.group(1));
            return parseUnit(suffix).of(amount);
        }
        final ByteUnit unit = parseUnit(suffix);
        // Trim redundant zeros before constructing the decimal. Keep at least one digit on each side of the point.
        int end = matcher.end(2);
        while (end > fractionStart + 1 && input.charAt(end - 1) == '0') {
            end--;
        }
        // Even one byte in EiB (2^-60) needs only 60 decimal places. Any additional nonzero digit implies a partial byte.
        if (end - fractionStart > 60) {
            throw new ArithmeticException("Fractional byte count");
        }
        final int lastIntegerDigit = matcher.end(1) - 1;
        final boolean negative = input.charAt(0) == '-';
        int start = negative || input.charAt(0) == '+' ? 1 : 0;
        while (start < lastIntegerDigit && input.charAt(start) == '0') {
            start++;
        }
        final BigDecimal magnitude = new BigDecimal(input.substring(start, end));
        final BigDecimal amount = negative ? magnitude.negate() : magnitude;
        return ofBytes(amount.multiply(BigDecimal.valueOf(unit.getBytes())).longValueExact());
    }

    /**
     * Resolves a case-sensitive unit suffix, defaulting to bytes.
     *
     * @param suffix The unit symbol or name, or null if omitted.
     * @return The byte unit, not null.
     * @throws IllegalArgumentException if the unit is unknown.
     */
    private static ByteUnit parseUnit(final String suffix) {
        if (suffix == null) {
            return ByteUnit.BYTES;
        }
        for (final ByteUnit unit : ByteUnit.values()) {
            if (suffix.equals(unit.name()) || suffix.equals(unit.getSymbol())) {
                return unit;
            }
        }
        throw new IllegalArgumentException("Unknown byte unit: " + suffix);
    }

    /**
     * The byte count.
     */
    private final long bytes;

    /**
     * Constructs a byte size.
     *
     * @param bytes The byte count.
     */
    private ByteSize(final long bytes) {
        this.bytes = bytes;
    }

    /**
     * Compares this size with another by byte count.
     *
     * @param other The other byte size, not null.
     * @return A negative integer, zero, or a positive integer if this size is less than, equal to, or greater than the other size.
     * @throws NullPointerException if {@code other} is null.
     */
    @Override
    public int compareTo(final ByteSize other) {
        return Long.compare(bytes, Objects.requireNonNull(other, "other").bytes);
    }

    /**
     * Divides this size by another byte size and rounds the quotient to an integer.
     *
     * <p>
     * Use this method to count blocks of any size. For example, a 1,025-byte entry fills two complete 512-byte records
     * and needs a third record for the last byte. To count units such as kibibytes, use {@link #to(ByteUnit, RoundingMode)}.
     * </p>
     *
     * <pre>{@code
     * ByteSize entry = ByteSize.ofBytes(1025);
     * ByteSize record = ByteSize.ofBytes(512);
     * entry.dividedBy(record, RoundingMode.FLOOR);    // 2
     * entry.dividedBy(record, RoundingMode.CEILING);  // 3
     * entry.dividedByExact(record);                   // throws ArithmeticException
     * }</pre>
     *
     * <p>
     * Either size can be negative. For example, dividing 5 bytes by -2 bytes gives -2 with {@link RoundingMode#DOWN}
     * and -3 with {@link RoundingMode#FLOOR}. Use {@link #dividedByExact(ByteSize)} to reject a fractional quotient.
     * </p>
     *
     * @param divisor The nonzero byte size to divide by, not null.
     * @param roundingMode How to round the quotient, not null.
     * @return The rounded quotient, without a unit.
     * @throws ArithmeticException if the divisor is zero, the quotient overflows a {@code long}, or rounding is necessary and the mode is
     *         {@link RoundingMode#UNNECESSARY}.
     * @throws NullPointerException if {@code divisor} or {@code roundingMode} is null.
     * @see #dividedByExact(ByteSize)
     */
    public long dividedBy(final ByteSize divisor, final RoundingMode roundingMode) {
        return divide(bytes, Objects.requireNonNull(divisor, "divisor").bytes, roundingMode);
    }

    /**
     * Divides this size by another byte size without rounding.
     *
     * <p>
     * Equivalent to {@code dividedBy(divisor, RoundingMode.UNNECESSARY)}. The byte count must be an exact multiple of the divisor's byte count.
     * Dividing {@link Long#MIN_VALUE} bytes by -1 byte overflows a {@code long}.
     * </p>
     *
     * @param divisor The nonzero byte size to divide by, not null.
     * @return The exact integer quotient, without a unit.
     * @throws ArithmeticException if the divisor is zero, the quotient has a fractional part, or the quotient overflows a {@code long}.
     * @throws NullPointerException if {@code divisor} is null.
     * @see #dividedBy(ByteSize, RoundingMode)
     * @see #toExact(ByteUnit)
     */
    public long dividedByExact(final ByteSize divisor) {
        return dividedBy(divisor, RoundingMode.UNNECESSARY);
    }

    /**
     * Tests whether another object is a byte size with the same byte count.
     *
     * @param obj The object to compare with, may be null.
     * @return Whether the object is an equal byte size.
     */
    @Override
    public boolean equals(final Object obj) {
        return this == obj || obj instanceof ByteSize && bytes == ((ByteSize) obj).bytes;
    }

    /**
     * Formats this size using the largest exact unit, keeping zero in bytes.
     *
     * @param units The units in increasing order, each a multiple of the preceding unit.
     * @return The signed amount and unit symbol separated by a space.
     */
    private String format(final ByteUnit[] units) {
        ByteUnit unit = ByteUnit.BYTES;
        if (!isZero()) {
            for (final ByteUnit candidate : units) {
                if (!isMultipleOf(candidate)) {
                    break;
                }
                unit = candidate;
            }
        }
        return bytes / unit.getBytes() + " " + unit.getSymbol();
    }

    /**
     * Computes a hash code from the byte count.
     *
     * @return The hash code.
     */
    @Override
    public int hashCode() {
        return Long.hashCode(bytes);
    }

    /**
     * Tests whether this size is a whole number of the specified units.
     *
     * <p>
     * Use this method to validate a size before passing it to an API that accepts only whole units.
     * For example, 1536 bytes is one full kibibyte plus 512 bytes, so {@code ByteSize.ofBytes(1536).isMultipleOf(ByteUnit.KIBIBYTES)} returns
     * {@code false}. Zero is a multiple of every unit. Negative sizes follow the same divisibility rule as positive sizes.
     * </p>
     *
     * <p>
     * A result of {@code true} means {@link #toExact(ByteUnit)} can convert this size without discarding bytes.
     * The unit count may still exceed the range of an {@code int} for {@link #toIntExact(ByteUnit)}.
     * </p>
     *
     * @param unit The unit to test, not null.
     * @return Whether the byte count is divisible by the number of bytes in one unit.
     * @throws NullPointerException if {@code unit} is null.
     */
    public boolean isMultipleOf(final ByteUnit unit) {
        return bytes % Objects.requireNonNull(unit, "unit").getBytes() == 0;
    }

    /**
     * Tests whether this size is negative.
     *
     * <p>
     * When this value represents a change calculated as the new size minus the old size, a negative value indicates a decrease.
     * </p>
     *
     * @return Whether the byte count is less than zero.
     */
    public boolean isNegative() {
        return bytes < 0;
    }

    /**
     * Tests whether this size is positive.
     *
     * <p>
     * Use this method to check that a buffer size is at least one byte. For example, a size of one byte is positive even though
     * {@code to(ByteUnit.KIBIBYTES, RoundingMode.FLOOR)} returns zero.
     * </p>
     *
     * @return Whether the byte count is greater than zero.
     * @see #isNegative()
     * @see #isZero()
     */
    public boolean isPositive() {
        return bytes > 0;
    }

    /**
     * Tests whether this size is zero.
     *
     * @return Whether the byte count is zero.
     */
    public boolean isZero() {
        return bytes == 0;
    }

    /**
     * Subtracts the given size from this size. The result can be negative.
     *
     * @param other The byte size to subtract, not null.
     * @return The difference, not null.
     * @throws ArithmeticException if the difference in bytes overflows a {@code long}.
     * @throws NullPointerException if {@code other} is null.
     * @see #plus(ByteSize)
     */
    public ByteSize minus(final ByteSize other) {
        return ofBytes(Math.subtractExact(bytes, Objects.requireNonNull(other, "other").bytes));
    }

    /**
     * Adds the given size to this size.
     *
     * @param other The byte size to add, not null.
     * @return The sum, not null.
     * @throws ArithmeticException if the sum in bytes overflows a {@code long}.
     * @throws NullPointerException if {@code other} is null.
     * @see #minus(ByteSize)
     */
    public ByteSize plus(final ByteSize other) {
        return ofBytes(Math.addExact(bytes, Objects.requireNonNull(other, "other").bytes));
    }

    /**
     * Converts this size to whole units using the given rounding mode.
     *
     * <p>
     * For a nonnegative size, use {@link RoundingMode#FLOOR} to count complete units or {@link RoundingMode#CEILING} to allocate enough space.
     * For example, a budget of 1,536 MiB holds one complete 1 GiB buffer. Storing 1,536 MiB of data requires two 1 GiB blocks.
     * </p>
     *
     * <pre>{@code
     * ByteSize size = ByteUnit.MEBIBYTES.of(1536);
     * size.to(ByteUnit.GIBIBYTES, RoundingMode.FLOOR);        // 1
     * size.to(ByteUnit.GIBIBYTES, RoundingMode.CEILING);      // 2
     * size.to(ByteUnit.GIBIBYTES, RoundingMode.UNNECESSARY);  // throws ArithmeticException
     * }</pre>
     *
     * <p>
     * {@link RoundingMode#DOWN} truncates toward zero. For example, converting -1,500 bytes to kilobytes yields -1 with {@code DOWN}
     * and -2 with {@code FLOOR}. Use {@link RoundingMode#UNNECESSARY} or {@link #toExact(ByteUnit)} to reject a partial unit.
     * Use {@link #toBigDecimal(ByteUnit)} to preserve the fractional part.
     * </p>
     *
     * @param unit The target unit, not null.
     * @param roundingMode How to handle a partial unit, not null.
     * @return The rounded number of units.
     * @throws ArithmeticException if rounding is necessary and the mode is {@link RoundingMode#UNNECESSARY}.
     * @throws NullPointerException if {@code unit} or {@code roundingMode} is null.
     * @see #toBigDecimal(ByteUnit)
     * @see #toExact(ByteUnit)
     * @see #toInt(ByteUnit, RoundingMode)
     * @see BitSize#toBytes(RoundingMode)
     */
    public long to(final ByteUnit unit, final RoundingMode roundingMode) {
        return divide(bytes, Objects.requireNonNull(unit, "unit").getBytes(), roundingMode);
    }

    /**
     * Converts this size to an exact decimal number of units, including any fractional part.
     *
     * <p>
     * The byte count per unit is a power of 10 or a power of 2, so the quotient always has a terminating decimal expansion.
     * The conversion preserves every byte across the full {@code long} range. The scale of the result depends on the value and the unit.
     * </p>
     *
     * <pre>{@code
     * ByteSize size = ByteSize.ofBytes(1500);
     * size.toBigDecimal(ByteUnit.KILOBYTES).toPlainString();  // "1.5"
     * size.toBigDecimal(ByteUnit.KIBIBYTES).toPlainString();  // "1.46484375"
     * }</pre>
     *
     * <p>
     * The returned {@link BigDecimal} contains only the number of units. To preserve the size when reading it back with
     * {@link #parse(CharSequence)}, use {@link BigDecimal#toPlainString()} to avoid exponent notation and append the unit symbol.
     * Without a unit, the parser interprets the amount as bytes.
     * </p>
     *
     * <pre>{@code
     * ByteSize block = ByteSize.ofBytes(1536);
     * ByteUnit unit = ByteUnit.KIBIBYTES;
     * String text = block.toBigDecimal(unit).toPlainString() + " " + unit.getSymbol();
     * ByteSize.parse(text).equals(block);  // true
     * }</pre>
     *
     * <p>
     * To format a size in whole units, use {@link #toBinaryUnitString()}, {@link #toDecimalUnitString()}, or {@link #toString() ByteSize.toString()}.
     * </p>
     *
     * @param unit The target unit, not null.
     * @return The exact number of units, not null.
     * @throws NullPointerException if {@code unit} is null.
     * @see #to(ByteUnit, RoundingMode)
     * @see #toExact(ByteUnit)
     */
    public BigDecimal toBigDecimal(final ByteUnit unit) {
        final long divisor = Objects.requireNonNull(unit, "unit").getBytes();
        return BigDecimal.valueOf(bytes).divide(BigDecimal.valueOf(divisor));
    }

    /**
     * Formats this size in whole binary units without rounding.
     *
     * <p>
     * For a nonzero multiple of 1,024 bytes, this method chooses the largest binary unit from {@code KiB} through {@code EiB}
     * that divides the byte count exactly. Otherwise, it uses bytes. Zero is formatted as {@code "0 B"}.
     * The text is independent of the locale and {@link #parse(CharSequence)} recovers the exact size.
     * </p>
     *
     * <pre>{@code
     * ByteUnit.KIBIBYTES.of(1024).toBinaryUnitString();       // "1 MiB"
     * ByteUnit.KIBIBYTES.of(1536).toBinaryUnitString();       // "1536 KiB"
     * ByteSize.ofBytes(1536).toBinaryUnitString();            // "1536 B"
     * ByteSize.ofBytes(Long.MIN_VALUE).toBinaryUnitString();  // "-8 EiB"
     * }</pre>
     *
     * @return A decimal integer, one ASCII space, and the {@linkplain ByteUnit#getSymbol() unit symbol}, not null.
     * @see #toDecimalUnitString()
     * @see #toString()
     */
    public String toBinaryUnitString() {
        return format(BINARY_UNITS);
    }

    /**
     * Gets the signed byte count.
     *
     * <p>
     * Use this method when the receiving API expects a {@code long} byte count. It is equivalent to {@code toExact(ByteUnit.BYTES)}.
     * Use {@link #toBytesIntExact()} when the API requires an {@code int}.
     * </p>
     *
     * @return The byte count, positive, zero, or negative.
     */
    public long toBytes() {
        return bytes;
    }

    /**
     * Gets the signed byte count as an {@code int}, checking for overflow.
     *
     * <p>
     * Use this method for an API that accepts a byte count as an {@code int}, such as a buffer length.
     * It is equivalent to {@code toIntExact(ByteUnit.BYTES)}. Negative byte counts in the {@code int} range are valid.
     * If the length must be positive, check {@link #isPositive()} separately.
     * </p>
     *
     * <pre>{@code
     * ByteUnit.KIBIBYTES.of(64).toBytesIntExact();  // 65536
     * ByteUnit.GIBIBYTES.of(-2).toBytesIntExact();  // Integer.MIN_VALUE
     * ByteUnit.GIBIBYTES.of(2).toBytesIntExact();   // throws ArithmeticException
     * }</pre>
     *
     * @return The exact byte count.
     * @throws ArithmeticException if the byte count is outside the range of an {@code int}.
     * @see #toBytes()
     * @see #toIntExact(ByteUnit)
     */
    public int toBytesIntExact() {
        return Math.toIntExact(bytes);
    }

    /**
     * Formats this size in whole decimal units without rounding.
     *
     * <p>
     * For a nonzero multiple of 1,000 bytes, this method chooses the largest decimal unit from {@code kB} through {@code EB}
     * that divides the byte count exactly. Otherwise, it uses bytes. Zero is formatted as {@code "0 B"}.
     * The text is independent of the locale and {@link #parse(CharSequence)} recovers the exact size.
     * </p>
     *
     * <pre>{@code
     * ByteUnit.KILOBYTES.of(1000).toDecimalUnitString();  // "1 MB"
     * ByteUnit.KILOBYTES.of(1500).toDecimalUnitString();  // "1500 kB"
     * ByteSize.ofBytes(1500).toDecimalUnitString();       // "1500 B"
     * ByteSize.ofBytes(-64000).toDecimalUnitString();     // "-64 kB"
     * }</pre>
     *
     * @return A decimal integer, one ASCII space, and the {@linkplain ByteUnit#getSymbol() unit symbol}, not null.
     * @see #toBinaryUnitString()
     * @see #toString()
     */
    public String toDecimalUnitString() {
        return format(DECIMAL_UNITS);
    }

    /**
     * Converts this size to whole units without losing precision.
     *
     * <p>
     * Use this method when the conversion must preserve the original byte count. The byte count must be a multiple of the target unit's size in bytes.
     * Zero converts exactly to every unit. The same divisibility rule applies to positive and negative sizes.
     * Calling this method is equivalent to calling {@code to(unit, RoundingMode.UNNECESSARY)}.
     * Use {@link #to(ByteUnit, RoundingMode)} to round a partial unit or {@link #toBigDecimal(ByteUnit)} to keep the fractional part.
     * </p>
     *
     * <p>
     * Use {@link #isMultipleOf(ByteUnit)} to check divisibility before converting. If the receiving API requires an {@code int},
     * use {@link #toIntExact(ByteUnit)} to check the range as well.
     * </p>
     *
     * <pre>{@code
     * ByteSize.parse("1 MiB").toExact(ByteUnit.KIBIBYTES);   // 1024
     * ByteSize.ofBytes(-2048).toExact(ByteUnit.KIBIBYTES);   // -2
     * ByteSize.parse("128 kB").toExact(ByteUnit.KIBIBYTES);  // 125
     * ByteSize.ofBytes(-1).toExact(ByteUnit.KIBIBYTES);      // throws ArithmeticException
     * }</pre>
     *
     * @param unit The target unit, not null.
     * @return The exact number of whole units.
     * @throws ArithmeticException if the conversion would discard any bytes.
     * @throws NullPointerException if {@code unit} is null.
     * @see #toBytes()
     */
    public long toExact(final ByteUnit unit) {
        if (!isMultipleOf(unit)) {
            throw new ArithmeticException("Cannot convert " + this + " exactly to " + unit.getSymbol());
        }
        return bytes / unit.getBytes();
    }

    /**
     * Converts this size to whole units and checks that the rounded result fits in an {@code int}.
     *
     * <p>
     * Equivalent to {@code Math.toIntExact(to(unit, roundingMode))}. The range check applies after rounding.
     * For example, one byte more than {@link Integer#MAX_VALUE} kilobytes fits when rounded down to kilobytes, but rounding up overflows.
     * </p>
     *
     * <pre>{@code
     * ByteSize size = ByteSize.ofBytes(1000L * Integer.MAX_VALUE + 1);
     * size.toInt(ByteUnit.KILOBYTES, RoundingMode.FLOOR);    // Integer.MAX_VALUE
     * size.toInt(ByteUnit.KILOBYTES, RoundingMode.CEILING);  // throws ArithmeticException
     * }</pre>
     *
     * <p>
     * A positive size can round to zero. If the receiving API requires a positive count, check the result in the target unit.
     * </p>
     *
     * <pre>{@code
     * ByteSize oneByte = ByteSize.ofBytes(1);
     * oneByte.isPositive();                                     // true
     * oneByte.toInt(ByteUnit.KIBIBYTES, RoundingMode.FLOOR);    // 0
     * oneByte.toInt(ByteUnit.KIBIBYTES, RoundingMode.CEILING);  // 1
     * }</pre>
     *
     * @param unit The target unit, not null.
     * @param roundingMode How to handle a partial unit, not null.
     * @return The rounded number of units.
     * @throws ArithmeticException if rounding is necessary and the mode is {@link RoundingMode#UNNECESSARY}, or the rounded result overflows an {@code int}.
     * @throws NullPointerException if {@code unit} or {@code roundingMode} is null.
     * @see #to(ByteUnit, RoundingMode)
     * @see #toIntExact(ByteUnit)
     */
    public int toInt(final ByteUnit unit, final RoundingMode roundingMode) {
        return Math.toIntExact(to(unit, roundingMode));
    }

    /**
     * Converts this size to an exact number of whole units as an {@code int}.
     *
     * <p>
     * Use this method for an API that takes an {@code int} in a specific unit, such as a memory limit in kibibytes.
     * It is equivalent to {@code toInt(unit, RoundingMode.UNNECESSARY)}.
     * </p>
     *
     * <p>
     * The unit count must be between {@link Integer#MIN_VALUE} and {@link Integer#MAX_VALUE}, inclusive.
     * The byte count can exceed that range when converting to a larger unit. Zero converts exactly to every unit.
     * </p>
     *
     * <pre>{@code
     * ByteSize limit = ByteUnit.GIBIBYTES.of(2);
     * limit.toIntExact(ByteUnit.MEBIBYTES);  // 2048
     * limit.toIntExact(ByteUnit.BYTES);      // throws ArithmeticException (overflow)
     * }</pre>
     *
     * <p>
     * Even a small size can require rounding. For example, 1,536 bytes is 1.5 KiB.
     * Use {@link #toInt(ByteUnit, RoundingMode)} to choose how to handle the partial kibibyte.
     * </p>
     *
     * <pre>{@code
     * ByteSize payload = ByteSize.ofBytes(1536);
     * payload.toInt(ByteUnit.KIBIBYTES, RoundingMode.CEILING);  // 2
     * payload.toIntExact(ByteUnit.KIBIBYTES);                   // throws ArithmeticException (partial unit)
     * }</pre>
     *
     * @param unit The target unit, not null.
     * @return The exact number of whole units.
     * @throws ArithmeticException if the conversion would discard bytes or the unit count is outside the range of an {@code int}.
     * @throws NullPointerException if {@code unit} is null.
     * @see #toBytesIntExact()
     * @see #toExact(ByteUnit)
     * @see #toInt(ByteUnit, RoundingMode)
     */
    public int toIntExact(final ByteUnit unit) {
        return Math.toIntExact(toExact(unit));
    }

    /**
     * Formats this size as its decimal byte count followed by {@code B}.
     *
     * <p>
     * The result is exact and independent of the locale and the unit used to create this instance. For example, one kibibyte is formatted as {@code 1024B}.
     * Negative values retain their minus sign, allowing signed changes to be formatted and parsed again with {@link #parse(CharSequence)}.
     * </p>
     *
     * @return The byte count followed by {@code B}.
     * @see #toBinaryUnitString()
     * @see #toDecimalUnitString()
     */
    @Override
    public String toString() {
        return bytes + ByteUnit.BYTES.getSymbol();
    }
}
