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
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable data size expressed as a signed count of bytes.
 *
 * <p>
 * A {@code DataSize} can represent a file size, a memory limit, or a change in storage usage. For example, a decrease from 5 MiB to 3 MiB is a change of
 * -2 MiB. Each instance stores only the byte count and can be shared safely between threads.
 * </p>
 *
 * <h2>Creating a data size</h2>
 *
 * <p>
 * Use {@link #ofBytes(long)} for a byte count, {@link #of(long, DataUnit)} for a whole number of units, or {@link #parse(CharSequence)} for text.
 * You can also start with the unit and call {@link DataUnit#of(long)}, as in {@code DataUnit.MEBIBYTES.of(256)}. {@link #ZERO} represents zero bytes.
 * </p>
 *
 * <h3>Kilo and kibi</h3>
 *
 * <ul>
 * <li><strong>Kilo</strong> ({@code k}) is the decimal prefix for 10<sup>3</sup>. One {@link DataUnit#KILOBYTES kilobyte} ({@code 1 kB}) is 1,000 bytes.</li>
 * <li><strong>Kibi</strong> ({@code Ki}) is the binary prefix for 2<sup>10</sup>. One {@link DataUnit#KIBIBYTES kibibyte} ({@code 1 KiB}) is 1,024 bytes.</li>
 * </ul>
 *
 * <p>
 * One kibibyte is 24 bytes larger than one kilobyte. The parser accepts {@code kB} and {@code KiB} and rejects the ambiguous spelling {@code KB}.
 * The lowercase {@code i} identifies a binary prefix in larger units too, as in {@code MiB} (mebibytes) and {@code GiB} (gibibytes).
 * See {@link DataUnit} for the complete table of units, symbols, and byte counts.
 * </p>
 *
 * <pre>{@code
 * DataSize.of(2, DataUnit.KILOBYTES).toBytes();  // 2000
 * DataSize.of(2, DataUnit.KIBIBYTES).toBytes();  // 2048
 * DataSize.parse("1 MB").toBytes();              // 1000000
 * DataSize.parse("1 MiB").toBytes();             // 1048576
 * }</pre>
 *
 * <h2>Comparing sizes and checking limits</h2>
 *
 * <p>
 * Equality, hashing, and natural ordering depend only on the signed byte count. For example, 1024 bytes and 1 KiB are equal and have the same hash code.
 * Use {@link #compareTo(DataSize)} to check a limit at byte precision. Converting both sizes to whole kibibytes first can hide a difference of one byte.
 * </p>
 *
 * <pre>{@code
 * DataSize limit = DataSize.parse("1 KiB");
 * DataSize actual = DataSize.ofBytes(1025);
 * limit.equals(DataSize.ofBytes(1024));                // true
 * boolean exceedsLimit = actual.compareTo(limit) > 0;  // true
 * actual.to(DataUnit.KIBIBYTES);                       // 1
 * }</pre>
 *
 * <h2>Choosing a conversion</h2>
 *
 * <ul>
 * <li>Use {@link #toBytes()} for a {@code long} byte count or {@link #toBytesIntExact()} for an {@code int} byte count, such as a buffer length.</li>
 * <li>Use {@link #to(DataUnit)} when only complete units matter, such as the number of full kibibytes transferred so far.</li>
 * <li>Use {@link #toExact(DataUnit)} for a {@code long} or {@link #toIntExact(DataUnit)} for an {@code int} when the result must preserve every byte,
 * as with a memory limit expressed in whole kibibytes. Use {@link #isMultipleOf(DataUnit)} to check divisibility before converting.</li>
 * </ul>
 *
 * <p>
 * Exact conversions throw {@link ArithmeticException} if the result would discard bytes or exceed the range of the return type.
 * The range check applies to the count in the requested unit. For example, 2 GiB fits in an {@code int} as 2048 MiB but exceeds the range in bytes.
 * </p>
 *
 * <pre>{@code
 * DataSize buffer = DataSize.ofBytes(1536);
 * buffer.toBytesIntExact();                 // 1536
 * buffer.to(DataUnit.KIBIBYTES);            // 1
 * buffer.isMultipleOf(DataUnit.KIBIBYTES);  // false
 * buffer.toExact(DataUnit.KIBIBYTES);       // throws ArithmeticException
 * }</pre>
 *
 * <p>
 * {@link #to(DataUnit)} truncates toward zero. Positive and negative sizes smaller in magnitude than one target unit convert to zero.
 * Use {@link #isNegative()}, {@link #isZero()}, or {@link #isPositive()} on the original size to check the sign at byte precision.
 * </p>
 *
 * <pre>{@code
 * DataSize change = DataSize.ofBytes(-1500);
 * change.to(DataUnit.KILOBYTES);  // -1
 * change.to(DataUnit.MEBIBYTES);  // 0
 * change.isNegative();            // true
 * change.isZero();                // false
 * change.toBytes();               // -1500
 * }</pre>
 *
 * <h2>Parsing and formatting</h2>
 *
 * <p>
 * {@link #parse(CharSequence)} accepts a decimal integer with an optional sign and an optional unit. The default unit is bytes. A unit can be a
 * case-sensitive symbol or enum constant name, either adjacent to the amount or separated by one ASCII space. For example, {@code "2KiB"},
 * {@code "2 KiB"}, and {@code "2 KIBIBYTES"} are equivalent. The parser rejects fractional amounts and leading or trailing whitespace.
 * </p>
 *
 * <p>
 * {@link #toString()} always writes the decimal byte count followed by {@code B}, independently of the locale. Parsing this text recovers the exact value,
 * including its sign. The original unit and spelling are discarded.
 * </p>
 *
 * <pre>{@code
 * DataSize size = DataSize.parse("+002 KiB");
 * size.toString();                               // "2048B"
 * DataSize.parse(size.toString()).equals(size);  // true
 * }</pre>
 *
 * <h2>Range and overflow</h2>
 *
 * <p>
 * The byte count ranges from {@link Long#MIN_VALUE} to {@link Long#MAX_VALUE}, inclusive. {@link #of(long, DataUnit)}, {@link DataUnit#of(long)}, and
 * {@link #parse(CharSequence)} throw {@link ArithmeticException} if multiplying the amount by the number of bytes per unit would overflow a {@code long}.
 * For example, -8 EiB is exactly {@code Long.MIN_VALUE} bytes, while 8 EiB exceeds {@code Long.MAX_VALUE} by one byte.
 * </p>
 *
 * @since 1.0.0
 * @see DataUnit
 */
public final class DataSize implements Comparable<DataSize>, Serializable {

    /**
     * A size of zero bytes.
     */
    public static final DataSize ZERO = new DataSize(0);

    private static final long serialVersionUID = 1L;

    /**
     * A signed decimal integer with at most 19 significant digits, optionally followed by a space and a unit name or symbol.
     * The longest supported unit names contain nine letters. Leading zeros are matched possessively to avoid backtracking through them.
     */
    private static final Pattern PARSE_PATTERN = Pattern.compile("([+-]?(?:0++|0*+[1-9][0-9]{0,18}))(?: ?([a-zA-Z]{1,9}))?");

    /**
     * Creates a data size from an amount in the specified unit.
     *
     * <p>
     * Negative amounts can represent decreases in data usage. For example, {@code of(-2, DataUnit.MEBIBYTES)} can represent a reduction of 2 MiB.
     * </p>
     *
     * @param amount The amount, positive, zero, or negative.
     * @param unit The unit of the amount, not null.
     * @return The data size, not null.
     * @throws ArithmeticException if the byte count overflows a {@code long}.
     * @throws NullPointerException if {@code unit} is null.
     * @see DataUnit#of(long)
     */
    public static DataSize of(final long amount, final DataUnit unit) {
        return Objects.requireNonNull(unit, "unit").of(amount);
    }

    /**
     * Creates a data size from a byte count.
     *
     * <p>
     * Negative byte counts preserve the direction of size differences. For example, {@code ofBytes(-512)} can represent 512 fewer bytes used after an update.
     * </p>
     *
     * @param bytes The byte count, positive, zero, or negative.
     * @return The data size, not null.
     */
    public static DataSize ofBytes(final long bytes) {
        return bytes == 0 ? ZERO : new DataSize(bytes);
    }

    /**
     * Parses a data size from a signed decimal integer and an optional unit.
     *
     * <p>
     * The amount consists of one or more ASCII digits, optionally preceded by {@code +} or {@code -}. Any number of leading zeros is accepted. At most
     * 19 significant digits are allowed, excluding leading zeros, and the amount must fit in a {@code long}. The unit contains one to nine ASCII letters
     * and must match a {@link DataUnit} constant name or {@linkplain DataUnit#getSymbol() symbol} case-sensitively. It may be separated from the amount by
     * a single ASCII space ({@code U+0020}). An omitted unit means bytes. No other whitespace, fractions, exponents, or grouping separators are accepted.
     * </p>
     *
     * <p>
     * One decimal kilobyte ({@code kB}) is 1,000 bytes and one binary kibibyte ({@code KiB}) is 1,024 bytes.
     * </p>
     *
     * <p>
     * A negative amount such as {@code "-2 MiB"} can represent a decrease in storage usage. Nonzero amounts retain their sign.
     * All forms of zero, including {@code "-0 KiB"}, return {@link #ZERO}. Use {@link #isNegative()} to reject negative sizes.
     * </p>
     *
     * <pre>{@code
     * DataSize.parse("42").toBytes();               // 42
     * DataSize.parse("42 BYTES").toBytes();         // 42
     * DataSize.parse("2kB").toBytes();              // 2000
     * DataSize.parse("2 KILOBYTES").toBytes();      // 2000
     * DataSize.parse("2KiB").toBytes();             // 2048
     * DataSize.parse("2 KIBIBYTES").toBytes();      // 2048
     * DataSize.parse("+3 MB").toBytes();            // 3000000
     * DataSize.parse("-2 MEBIBYTES").toBytes();     // -2097152
     * DataSize.parse("00042").toBytes();            // 42
     * DataSize.parse("+0002 kB").toBytes();         // 2000
     * DataSize.parse("-0002 KIBIBYTES").toBytes();  // -2048
     * DataSize.parse("-0 KiB").toBytes();           // 0
     * }</pre>
     *
     * @param text The text to parse, not null.
     * @return The data size, not null.
     * @throws NullPointerException if {@code text} is null.
     * @throws IllegalArgumentException if the syntax is invalid, including more than 19 significant digits, or the unit is unknown.
     * @throws NumberFormatException if the amount has at most 19 significant digits but is outside the range of a {@code long}.
     * @throws ArithmeticException if the byte count overflows a {@code long}.
     */
    public static DataSize parse(final CharSequence text) {
        final String input = Objects.requireNonNull(text, "text").toString();
        final Matcher matcher = PARSE_PATTERN.matcher(input);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid data size: " + input);
        }
        final long amount = Long.parseLong(matcher.group(1));
        final String suffix = matcher.group(2);
        if (suffix == null) {
            return ofBytes(amount);
        }
        for (final DataUnit unit : DataUnit.values()) {
            if (suffix.equals(unit.name()) || suffix.equals(unit.getSymbol())) {
                return of(amount, unit);
            }
        }
        throw new IllegalArgumentException("Unknown data unit: " + suffix);
    }

    /**
     * The byte count.
     */
    private final long bytes;

    /**
     * Constructs a data size.
     *
     * @param bytes The byte count.
     */
    private DataSize(final long bytes) {
        this.bytes = bytes;
    }

    /**
     * Compares this data size with another by byte count.
     *
     * @param other The other data size, not null.
     * @return A negative integer, zero, or a positive integer if this size is less than, equal to, or greater than the other size.
     * @throws NullPointerException if {@code other} is null.
     */
    @Override
    public int compareTo(final DataSize other) {
        return Long.compare(bytes, Objects.requireNonNull(other, "other").bytes);
    }

    /**
     * Tests whether another object is a data size with the same byte count.
     *
     * @param obj The object to compare with, may be null.
     * @return Whether the object is an equal data size.
     */
    @Override
    public boolean equals(final Object obj) {
        return this == obj || obj instanceof DataSize && bytes == ((DataSize) obj).bytes;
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
     * Tests whether this data size is a whole number of the specified units.
     *
     * <p>
     * Use this method to validate a size before passing it to an API that accepts only whole units.
     * For example, 1536 bytes is one full kibibyte plus 512 bytes, so {@code DataSize.ofBytes(1536).isMultipleOf(DataUnit.KIBIBYTES)} returns
     * {@code false}. Zero is a multiple of every unit. Negative sizes follow the same divisibility rule as positive sizes.
     * </p>
     *
     * <p>
     * A result of {@code true} means {@link #toExact(DataUnit)} can convert this size without discarding bytes.
     * The unit count may still exceed the range of an {@code int} for {@link #toIntExact(DataUnit)}.
     * </p>
     *
     * @param unit The unit to test, not null.
     * @return Whether the byte count is divisible by the number of bytes in one unit.
     * @throws NullPointerException if {@code unit} is null.
     */
    public boolean isMultipleOf(final DataUnit unit) {
        return bytes % Objects.requireNonNull(unit, "unit").getBytes() == 0;
    }

    /**
     * Tests whether this data size is negative.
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
     * Tests whether this data size is positive.
     *
     * <p>
     * Use this method to check that a buffer size is at least one byte. For example, a size of one byte is positive even though
     * {@code to(DataUnit.KIBIBYTES)} returns zero.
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
     * Tests whether this data size is zero.
     *
     * @return Whether the byte count is zero.
     */
    public boolean isZero() {
        return bytes == 0;
    }

    /**
     * Converts this data size to whole units by truncating toward zero.
     *
     * <p>
     * Use this method when you can discard any remaining bytes. For example, a size of 1,500 bytes converts to 1 kilobyte,
     * and a size of -1,500 bytes converts to -1 kilobyte. Use {@link #toExact(DataUnit)} to reject a fractional result.
     * </p>
     *
     * @param unit The target unit, not null.
     * @return The number of whole units.
     * @throws NullPointerException if {@code unit} is null.
     */
    public long to(final DataUnit unit) {
        return bytes / Objects.requireNonNull(unit, "unit").getBytes();
    }

    /**
     * Gets the signed byte count.
     *
     * <p>
     * Use this method when the receiving API expects a {@code long} byte count. It is equivalent to {@code toExact(DataUnit.BYTES)}.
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
     * It is equivalent to {@code toIntExact(DataUnit.BYTES)}. Negative byte counts in the {@code int} range are valid.
     * If the length must be positive, check {@link #isPositive()} separately.
     * </p>
     *
     * <pre>{@code
     * DataUnit.KIBIBYTES.of(64).toBytesIntExact();  // 65536
     * DataUnit.GIBIBYTES.of(-2).toBytesIntExact();  // Integer.MIN_VALUE
     * DataUnit.GIBIBYTES.of(2).toBytesIntExact();   // throws ArithmeticException
     * }</pre>
     *
     * @return The exact byte count.
     * @throws ArithmeticException if the byte count is outside the range of an {@code int}.
     * @see #toBytes()
     * @see #toIntExact(DataUnit)
     */
    public int toBytesIntExact() {
        return Math.toIntExact(bytes);
    }

    /**
     * Converts this data size to whole units without losing precision.
     *
     * <p>
     * Use this method when the conversion must preserve the original byte count. The byte count must be a multiple of the target unit's size in bytes.
     * Zero converts exactly to every unit. The same divisibility rule applies to positive and negative sizes.
     * Use {@link #to(DataUnit)} when truncation toward zero is acceptable.
     * </p>
     *
     * <p>
     * Use {@link #isMultipleOf(DataUnit)} to check divisibility before converting. If the receiving API requires an {@code int},
     * use {@link #toIntExact(DataUnit)} to check the range as well.
     * </p>
     *
     * <pre>{@code
     * DataSize.parse("1 MiB").toExact(DataUnit.KIBIBYTES);   // 1024
     * DataSize.ofBytes(-2048).toExact(DataUnit.KIBIBYTES);   // -2
     * DataSize.parse("128 kB").toExact(DataUnit.KIBIBYTES);  // 125
     * DataSize.ofBytes(-1).toExact(DataUnit.KIBIBYTES);      // throws ArithmeticException
     * }</pre>
     *
     * @param unit The target unit, not null.
     * @return The exact number of whole units.
     * @throws ArithmeticException if the conversion would discard any bytes.
     * @throws NullPointerException if {@code unit} is null.
     * @see #toBytes()
     */
    public long toExact(final DataUnit unit) {
        if (!isMultipleOf(unit)) {
            throw new ArithmeticException("Cannot convert " + this + " exactly to " + unit.getSymbol());
        }
        return bytes / unit.getBytes();
    }

    /**
     * Converts this data size to an exact number of whole units as an {@code int}.
     *
     * <p>
     * Use this method for an API that takes an {@code int} in a specific unit, such as a memory limit in kibibytes.
     * It is equivalent to {@code Math.toIntExact(toExact(unit))}. Calling {@link Math#toIntExact(long)} on the result of
     * {@link #to(DataUnit)} cannot detect bytes already discarded by truncation.
     * </p>
     *
     * <p>
     * The unit count must be between {@link Integer#MIN_VALUE} and {@link Integer#MAX_VALUE}, inclusive.
     * The byte count can exceed that range when converting to a larger unit. Zero converts exactly to every unit.
     * </p>
     *
     * <pre>{@code
     * DataSize limit = DataUnit.GIBIBYTES.of(2);
     * limit.toIntExact(DataUnit.MEBIBYTES);                  // 2048
     * limit.toIntExact(DataUnit.BYTES);                      // throws ArithmeticException (overflow)
     * DataSize.ofBytes(1536).toIntExact(DataUnit.KIBIBYTES); // throws ArithmeticException (partial unit)
     * }</pre>
     *
     * @param unit The target unit, not null.
     * @return The exact number of whole units.
     * @throws ArithmeticException if the conversion would discard bytes or the unit count is outside the range of an {@code int}.
     * @throws NullPointerException if {@code unit} is null.
     * @see #toBytesIntExact()
     * @see #toExact(DataUnit)
     */
    public int toIntExact(final DataUnit unit) {
        return Math.toIntExact(toExact(unit));
    }

    /**
     * Formats this data size as its decimal byte count followed by {@code B}.
     *
     * <p>
     * The result is exact and independent of the locale and the unit used to create this instance. For example, one kibibyte is formatted as {@code 1024B}.
     * Negative values retain their minus sign, allowing signed changes to be formatted and parsed again with {@link #parse(CharSequence)}.
     * </p>
     *
     * @return The byte count followed by {@code B}.
     */
    @Override
    public String toString() {
        return bytes + DataUnit.BYTES.getSymbol();
    }
}
