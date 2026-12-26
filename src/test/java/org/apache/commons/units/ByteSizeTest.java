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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junitpioneer.jupiter.DefaultLocale;
import org.junitpioneer.jupiter.WritesDefaultLocale;

/**
 * Tests {@link ByteSize} parsing, formatting, comparisons, and conversions.
 *
 * <p>
 * Uses {@link BigInteger} to check multiplication, division, and remainders independently of the range of a {@code long}.
 * Checks fractional results by converting them back to bytes and uses {@link BigDecimal} to verify all rounding modes.
 * </p>
 */
class ByteSizeTest {

    /**
     * Checks integer and decimal conversions against arbitrary-precision arithmetic.
     *
     * @param size The size to convert.
     * @param unit The target unit.
     */
    private static void assertConversions(final ByteSize size, final ByteUnit unit) {
        final BigInteger[] result = BigInteger.valueOf(size.toBytes()).divideAndRemainder(BigInteger.valueOf(unit.getBytes()));
        final long quotient = result[0].longValueExact();
        final boolean exact = result[1].signum() == 0;
        final String message = size + " to " + unit;
        assertEquals(quotient, size.to(unit, RoundingMode.DOWN), message);
        assertEquals(exact, size.isMultipleOf(unit), message);
        if (exact) {
            assertEquals(quotient, size.toExact(unit), message);
        } else {
            assertThrows(ArithmeticException.class, () -> size.toExact(unit), message);
        }
        if (exact && quotient >= Integer.MIN_VALUE && quotient <= Integer.MAX_VALUE) {
            assertEquals(result[0].intValueExact(), size.toIntExact(unit), message);
        } else {
            assertThrows(ArithmeticException.class, () -> size.toIntExact(unit), message);
        }
        // Recover the original byte count without rounding, even for a fraction of an exbibyte.
        final BigDecimal units = size.toBigDecimal(unit);
        assertEquals(size.toBytes(), units.multiply(BigDecimal.valueOf(unit.getBytes())).longValueExact(), message);
        assertEquals(size, ByteSize.parse(units.toPlainString() + " " + unit.getSymbol()), message);
        for (final RoundingMode mode : RoundingMode.values()) {
            final String context = message + " with " + mode;
            if (!exact && mode == RoundingMode.UNNECESSARY) {
                assertThrows(ArithmeticException.class, () -> size.to(unit, mode), context);
                assertThrows(ArithmeticException.class, () -> size.toInt(unit, mode), context);
            } else {
                final long expected = units.setScale(0, mode).longValueExact();
                assertEquals(expected, size.to(unit, mode), context);
                if (expected >= Integer.MIN_VALUE && expected <= Integer.MAX_VALUE) {
                    assertEquals((int) expected, size.toInt(unit, mode), context);
                } else {
                    assertThrows(ArithmeticException.class, () -> size.toInt(unit, mode), context);
                }
            }
        }
    }

    /**
     * Checks the unit and spelling independently of the unit table by removing one exact factor at a time.
     *
     * @param size The original size.
     * @param text The formatted size.
     * @param factor The ratio between successive units.
     * @param symbols The symbols starting with bytes.
     */
    private static void assertFormat(final ByteSize size, final String text, final int factor, final String... symbols) {
        long amount = size.toBytes();
        int index = 0;
        while (amount != 0 && amount % factor == 0) {
            amount /= factor;
            index++;
        }
        assertEquals(amount + " " + symbols[index], text, size::toString);
        assertEquals(size, ByteSize.parse(text), text);
    }

    /**
     * Checks both exact formats and the original byte representation.
     *
     * @param bytes The signed byte count.
     */
    private static void assertFormats(final long bytes) {
        final ByteSize size = ByteSize.ofBytes(bytes);
        assertFormat(size, size.toBinaryUnitString(), 1024, "B", "KiB", "MiB", "GiB", "TiB", "PiB", "EiB");
        assertFormat(size, size.toDecimalUnitString(), 1000, "B", "kB", "MB", "GB", "TB", "PB", "EB");
        assertEquals(bytes + "B", size.toString());
    }

    /**
     * Checks factory results and overflow against arbitrary-precision multiplication.
     *
     * @param amount The amount in the specified unit.
     * @param unit The unit of the amount.
     */
    private static void assertOfMatchesBigInteger(final long amount, final ByteUnit unit) {
        final BigInteger expected = BigInteger.valueOf(amount).multiply(BigInteger.valueOf(unit.getBytes()));
        final String message = amount + " " + unit;
        if (expected.compareTo(BigInteger.valueOf(Long.MIN_VALUE)) < 0 || expected.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
            assertThrows(ArithmeticException.class, () -> ByteSize.of(amount, unit), message);
            assertThrows(ArithmeticException.class, () -> unit.of(amount), message);
        } else {
            final ByteSize size = ByteSize.of(amount, unit);
            assertEquals(expected.longValueExact(), size.toBytes(), message);
            assertEquals(size, unit.of(amount), message);
            assertEquals(amount, size.to(unit, RoundingMode.UNNECESSARY), message);
            assertEquals(amount, size.toExact(unit), message);
        }
    }

    /**
     * Supplies values around every representable positive power of two and both long limits.
     *
     * @return The distinct boundary byte counts in ascending order.
     */
    private static LongStream boundaryByteCounts() {
        final LongStream limits = LongStream.of(Long.MIN_VALUE, Long.MIN_VALUE + 1, Long.MIN_VALUE + 2, Long.MAX_VALUE - 2, Long.MAX_VALUE - 1, Long.MAX_VALUE);
        final LongStream powersOfTwo = LongStream.rangeClosed(0, 62).flatMap(exponent -> {
            final long power = 1L << exponent;
            return LongStream.of(-power - 1, -power, -power + 1, power - 1, power, power + 1);
        });
        return LongStream.concat(limits, powersOfTwo).distinct().sorted();
    }

    /**
     * Supplies non-String character sequences containing a byte size.
     *
     * @return The character sequences.
     */
    private static Stream<CharSequence> parseCharSequences() {
        return Stream.of(new StringBuilder("2 KiB"), new StringBuffer("2 KiB"), CharBuffer.wrap("2 KiB"),
            new StringBuilder("2.048 kB"), new StringBuffer("2.048 kB"), CharBuffer.wrap("2.048 kB"));
    }

    /**
     * Repeats a character to build parser test inputs.
     *
     * @param ch The character to repeat.
     * @param count The number of repetitions.
     * @return The repeated character string.
     */
    private static String repeat(final char ch, final int count) {
        final char[] chars = new char[count];
        Arrays.fill(chars, ch);
        return new String(chars);
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, Long.MIN_VALUE + 1, -(1L << 53) - 1, -(1L << 53), (1L << 53) - 1, 1L << 53,
        Long.MAX_VALUE - 2, Long.MAX_VALUE - 1})
    void testAdjacentPrecisionBoundaries(final long bytes) {
        final ByteSize lower = ByteSize.ofBytes(bytes);
        final ByteSize upper = ByteSize.ofBytes(bytes + 1);
        assertNotEquals(lower, upper);
        assertNotEquals(upper, lower);
        assertEquals(-1, Integer.signum(lower.compareTo(upper)));
        assertEquals(1, Integer.signum(upper.compareTo(lower)));
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "-9223372036854775808, 9223372036854775807, -1",
        "9223372036854775807, -9223372036854775808, 1",
        "-9223372036854775808, -9223372036854775808, 0",
        "9223372036854775807, 9223372036854775807, 0",
        "-1, 0, -1",
        "0, 1, -1",
        "1, 0, 1",
        "0, -1, 1",
        "0, 0, 0"
    })
    // @formatter:on
    void testCompareTo(final long first, final long second, final int expected) {
        assertEquals(expected, Integer.signum(ByteSize.ofBytes(first).compareTo(ByteSize.ofBytes(second))));
    }

    @Test
    void testCompareToNull() {
        assertThrows(NullPointerException.class, () -> ByteSize.ZERO.compareTo(null));
    }

    @Test
    void testDecimalAndBinaryUnits() {
        assertEquals(1000, ByteSize.of(1, ByteUnit.KILOBYTES).toBytes());
        assertEquals(1024, ByteSize.of(1, ByteUnit.KIBIBYTES).toBytes());
        assertNotEquals(ByteSize.of(1, ByteUnit.KILOBYTES), ByteSize.of(1, ByteUnit.KIBIBYTES));
        assertEquals(0, ByteSize.of(1, ByteUnit.KILOBYTES).to(ByteUnit.KIBIBYTES, RoundingMode.FLOOR));
        assertEquals(1, ByteSize.of(1, ByteUnit.KIBIBYTES).to(ByteUnit.KILOBYTES, RoundingMode.FLOOR));
    }

    @Test
    void testEqualsAndHashCode() {
        final ByteSize size = ByteSize.of(1, ByteUnit.KIBIBYTES);
        final ByteSize equal = ByteSize.ofBytes(1024);
        assertEquals(size, size);
        assertEquals(size, equal);
        assertEquals(equal, size);
        assertEquals(size.hashCode(), equal.hashCode());
        assertEquals(0, size.compareTo(equal));
        assertEquals(ByteSize.of(128, ByteUnit.KIBIBYTES), ByteSize.ofBytes(131072));
        assertNotEquals(size, ByteSize.of(1, ByteUnit.KILOBYTES));
        assertNotEquals(size, ByteSize.ofBytes(-1024));
        assertNotEquals(size, ByteSize.ofBytes((1L << 32) + 1024));
        assertNotEquals(size, null);
        assertNotEquals(size, "1024B");
        assertNotEquals(ByteSize.ofBytes(Long.MIN_VALUE), ByteSize.ofBytes(Long.MAX_VALUE));
    }

    @Test
    void testFormatAllShortValues() {
        for (int bytes = Short.MIN_VALUE; bytes <= Short.MAX_VALUE; bytes++) {
            assertFormats(bytes);
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testFormatBoundaries(final long bytes) {
        assertFormats(bytes);
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "0, 0 B, 0 B",
        "-0 EiB, 0 B, 0 B",
        "1, 1 B, 1 B",
        "-1, -1 B, -1 B",
        "1000, 1000 B, 1 kB",
        "1024, 1 KiB, 1024 B",
        "1500, 1500 B, 1500 B",
        "1536, 1536 B, 1536 B",
        "-64000, -64000 B, -64 kB",
        "64 KiB, 64 KiB, 65536 B",
        "-64 KiB, -64 KiB, -65536 B",
        "+0128 kB, 125 KiB, 128 kB",
        "125 KIBIBYTES, 125 KiB, 128 kB",
        "-128000, -125 KiB, -128 kB",
        "1024000, 1000 KiB, 1024 kB",
        "1000 kB, 1000000 B, 1 MB",
        "1024 KiB, 1 MiB, 1048576 B",
        "1500 kB, 1500000 B, 1500 kB",
        "1536 KiB, 1536 KiB, 1572864 B",
        "1536 MiB, 1536 MiB, 1610612736 B",
        "9007199254740993, 9007199254740993 B, 9007199254740993 B",
        "1 EB, 976562500000000 KiB, 1 EB",
        "1 EiB, 1 EiB, 1152921504606846976 B",
        "-9223372036854775808, -8 EiB, -9223372036854775808 B",
        "9223372036854775807, 9223372036854775807 B, 9223372036854775807 B"
    })
    // @formatter:on
    void testFormatExamples(final String input, final String binary, final String decimal) {
        final ByteSize size = ByteSize.parse(input);
        assertEquals(binary, size.toBinaryUnitString());
        assertEquals(decimal, size.toDecimalUnitString());
        assertEquals(size, ByteSize.parse(binary));
        assertEquals(size, ByteSize.parse(decimal));
    }

    @Test
    @DefaultLocale("ar-EG")
    void testFormatIndependentOfLocale() {
        assertEquals("-125 KiB", ByteSize.ofBytes(-128000).toBinaryUnitString());
        assertEquals("-128 kB", ByteSize.ofBytes(-128000).toDecimalUnitString());
        assertFormats(Long.MAX_VALUE);
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testFormatUnitMultiples(final ByteUnit unit) {
        final long factor = unit.getBytes();
        // Check exact multiples and their immediate neighbors, including the extreme representable multiples.
        for (final long amount : new long[] {Long.MIN_VALUE / factor, -7, -2, -1, 0, 1, 2, 7, Long.MAX_VALUE / factor}) {
            final long bytes = Math.multiplyExact(amount, factor);
            assertFormats(bytes);
            if (bytes > Long.MIN_VALUE) {
                assertFormats(bytes - 1);
            }
            if (bytes < Long.MAX_VALUE) {
                assertFormats(bytes + 1);
            }
        }
        final Random random = new Random(0xF04A7);
        for (int i = 0; i < 256; i++) {
            final long bytes = random.nextLong();
            assertFormats(bytes / factor * factor);
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testIsNegativePositiveAndZero(final long bytes) {
        final ByteSize size = ByteSize.ofBytes(bytes);
        assertEquals(bytes < 0, size.isNegative());
        assertEquals(bytes > 0, size.isPositive());
        assertEquals(bytes == 0, size.isZero());
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testOf(final ByteUnit unit) {
        final BigInteger factor = BigInteger.valueOf(unit.getBytes());
        for (final long amount : new long[] {-7, -1, 0, 1, 7}) {
            final ByteSize size = ByteSize.of(amount, unit);
            assertEquals(factor.multiply(BigInteger.valueOf(amount)).longValueExact(), size.toBytes());
            assertEquals(amount, size.toExact(unit));
        }
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = "BYTES", mode = Mode.EXCLUDE)
    void testOfBoundaries(final ByteUnit unit) {
        final BigInteger factor = BigInteger.valueOf(unit.getBytes());
        final long minimum = BigInteger.valueOf(Long.MIN_VALUE).divide(factor).longValueExact();
        final long maximum = BigInteger.valueOf(Long.MAX_VALUE).divide(factor).longValueExact();
        assertEquals(BigInteger.valueOf(minimum).multiply(factor).longValueExact(), ByteSize.of(minimum, unit).toBytes());
        assertEquals(BigInteger.valueOf(maximum).multiply(factor).longValueExact(), ByteSize.of(maximum, unit).toBytes());
        assertThrows(ArithmeticException.class, () -> ByteSize.of(minimum - 1, unit));
        assertThrows(ArithmeticException.class, () -> ByteSize.of(maximum + 1, unit));
        assertThrows(ArithmeticException.class, () -> ByteSize.of(Long.MIN_VALUE, unit));
        assertThrows(ArithmeticException.class, () -> ByteSize.of(Long.MAX_VALUE, unit));
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testOfBytes(final long bytes) {
        assertEquals(bytes, ByteSize.ofBytes(bytes).toBytes());
        assertEquals(bytes, ByteSize.of(bytes, ByteUnit.BYTES).toBytes());
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -1, 0, 1, Long.MAX_VALUE})
    void testOfNullUnit(final long amount) {
        assertThrows(NullPointerException.class, () -> ByteSize.of(amount, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9223372036854775808", "+9223372036854775808", "-9223372036854775809",
        "0009223372036854775808", "+0009223372036854775808", "-0009223372036854775809"})
    void testParseAmountOverflow(final String amount) {
        assertThrows(NumberFormatException.class, () -> ByteSize.parse(amount));
        assertThrows(ArithmeticException.class, () -> ByteSize.parse(amount + ".0"));
        for (final ByteUnit unit : ByteUnit.values()) {
            assertThrows(NumberFormatException.class, () -> ByteSize.parse(amount + unit.getSymbol()));
            assertThrows(NumberFormatException.class, () -> ByteSize.parse(amount + " " + unit.name()));
        }
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = "BYTES", mode = Mode.EXCLUDE)
    void testParseBoundaries(final ByteUnit unit) {
        final BigInteger factor = BigInteger.valueOf(unit.getBytes());
        final long minimum = BigInteger.valueOf(Long.MIN_VALUE).divide(factor).longValueExact();
        final long maximum = BigInteger.valueOf(Long.MAX_VALUE).divide(factor).longValueExact();
        for (final String suffix : new String[] {unit.name(), " " + unit.name(), unit.getSymbol(), " " + unit.getSymbol()}) {
            assertEquals(BigInteger.valueOf(minimum).multiply(factor).longValueExact(), ByteSize.parse(minimum + suffix).toBytes(), suffix);
            assertEquals(BigInteger.valueOf(maximum).multiply(factor).longValueExact(), ByteSize.parse(maximum + suffix).toBytes(), suffix);
            assertThrows(ArithmeticException.class, () -> ByteSize.parse(minimum - 1 + suffix), suffix);
            assertThrows(ArithmeticException.class, () -> ByteSize.parse(maximum + 1 + suffix), suffix);
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testParseBytes(final long bytes) {
        for (final String suffix : new String[] {"", "B", " B", "BYTES", " BYTES"}) {
            assertEquals(bytes, ByteSize.parse(bytes + suffix).toBytes());
            if (bytes >= 0) {
                assertEquals(bytes, ByteSize.parse("+" + bytes + suffix).toBytes());
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"2 KiB, 2048", "-2 MB, -2000000", "-0.5 KiB, -512"})
    void testParseCharBuffer(final String text, final long expected) {
        final CharBuffer buffer = CharBuffer.wrap("[" + text + "]", 1, text.length() + 1).asReadOnlyBuffer();
        buffer.mark();
        assertEquals(expected, ByteSize.parse(buffer).toBytes());
        assertEquals(1, buffer.position());
        assertEquals(text.length() + 1, buffer.limit());
        assertSame(buffer, buffer.reset());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2 KB", "1.5 KB", "1. KiB"})
    void testParseCharBufferInvalid(final String text) {
        final CharBuffer buffer = CharBuffer.wrap("[" + text + "]", 1, text.length() + 1).asReadOnlyBuffer();
        buffer.mark();
        assertThrows(IllegalArgumentException.class, () -> ByteSize.parse(buffer));
        assertEquals(1, buffer.position());
        assertEquals(text.length() + 1, buffer.limit());
        assertSame(buffer, buffer.reset());
    }

    @ParameterizedTest
    @MethodSource("parseCharSequences")
    void testParseCharSequence(final CharSequence text) {
        assertEquals(2048, ByteSize.parse(text).toBytes());
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "42, 42",
        "42B, 42",
        "42 BYTES, 42",
        "2kB, 2000",
        "2 KILOBYTES, 2000",
        "2KiB, 2048",
        "2 KIBIBYTES, 2048",
        "+3 MB, 3000000",
        "-2 MEBIBYTES, -2097152",
        "00042, 42",
        "+00042, 42",
        "-00042, -42",
        "00042B, 42",
        "+0002 kB, 2000",
        "-0002 KIBIBYTES, -2048",
        "42.0, 42",
        "1.0, 1",
        "-00042.000 BYTES, -42",
        "1.5 MiB, 1572864",
        "1.5 MEBIBYTES, 1572864",
        "+0001.5000MiB, 1572864",
        "1.5MB, 1500000",
        "1.5 kB, 1500",
        "0.1 kB, 100",
        "0.125 KiB, 128",
        "0.0009765625 KIBIBYTES, 1",
        "4.096 kB, 4096",
        "-0.5 GiB, -536870912",
        "-0000.001KILOBYTES, -1",
        "1.5 GiB, 1610612736",
        "9007199254740.993 kB, 9007199254740993",
        "0.000000000000000001 EB, 1",
        "0.000000000000000000867361737988403547205962240695953369140625 EiB, 1",
        "9.223372036854775807 EB, 9223372036854775807",
        "-9.223372036854775808 EB, -9223372036854775808"
    })
    // @formatter:on
    void testParseExamples(final String text, final long expected) {
        assertEquals(expected, ByteSize.parse(text).toBytes());
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testParseFractionalBoundaries(final ByteUnit unit) {
        final BigDecimal factor = BigDecimal.valueOf(unit.getBytes());
        for (final long limit : new long[] {Long.MIN_VALUE, Long.MAX_VALUE}) {
            final BigDecimal bytes = BigDecimal.valueOf(limit);
            final BigDecimal outside = bytes.add(BigDecimal.valueOf(Long.signum(limit)));
            // Force a decimal point even for multiples of the unit, including both limits in bytes.
            final String exact = bytes.divide(factor).setScale(60).toPlainString();
            final String overflow = outside.divide(factor).setScale(60).toPlainString();
            for (final String suffix : new String[] {unit.name(), " " + unit.name(), unit.getSymbol(), " " + unit.getSymbol()}) {
                assertEquals(limit, ByteSize.parse(exact + suffix).toBytes(), exact + suffix);
                assertThrows(ArithmeticException.class, () -> ByteSize.parse(overflow + suffix), overflow + suffix);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.5", "1.5 B", "-0.1 BYTES", "0.1 KiB", "1.2 MiB", "0.0001kB", "-0.0000001 MB",
        "1.00000000000000001 KiB", "9223372036854775807.1", "-9223372036854775808.1 B", "9.223372036854775808 EB",
        "-9.223372036854775809 EB", "8.0 EiB", "-8.000000000000000001 EiB"})
    void testParseFractionalInexactOrOverflow(final String text) {
        assertThrows(ArithmeticException.class, () -> ByteSize.parse(text));
    }

    @Test
    void testParseFractionalPadding() {
        final String zeros = repeat('0', 10000);
        assertSame(ByteSize.ZERO, ByteSize.parse("-" + zeros + "." + zeros + " EiB"));
        assertEquals(-512, ByteSize.parse("-" + zeros + ".5" + zeros + " KiB").toBytes());
        assertEquals(1500, ByteSize.parse("+" + zeros + "1.5" + zeros + "kB").toBytes());
        assertThrows(ArithmeticException.class, () -> ByteSize.parse("1.5" + zeros + "1 MiB"));
        assertThrowsExactly(IllegalArgumentException.class, () -> ByteSize.parse("1." + zeros + " KiB!"));
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testParseFractionalScales(final ByteUnit unit) {
        final BigInteger factor = BigInteger.valueOf(unit.getBytes());
        // For each decimal scale, test the smallest exact positive amount and both neighbors, with both signs.
        for (int scale = 1; scale <= 61; scale++) {
            final BigInteger denominator = BigInteger.TEN.pow(scale);
            final BigInteger step = denominator.divide(denominator.gcd(factor));
            for (final BigInteger magnitude : new BigInteger[] {step.subtract(BigInteger.ONE), step, step.add(BigInteger.ONE)}) {
                for (final BigInteger unscaled : new BigInteger[] {magnitude, magnitude.negate()}) {
                    final String text = new BigDecimal(unscaled, scale).toPlainString() + " " + unit.getSymbol();
                    final BigInteger[] result = unscaled.multiply(factor).divideAndRemainder(denominator);
                    if (result[1].signum() == 0) {
                        assertEquals(result[0].longValueExact(), ByteSize.parse(text).toBytes(), text);
                    } else {
                        assertThrows(ArithmeticException.class, () -> ByteSize.parse(text), text);
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    @DefaultLocale("tr")
    void testParseIndependentOfLocale(final ByteUnit unit) {
        assertEquals(unit.getBytes(), ByteSize.parse("1 " + unit.name()).toBytes());
        assertEquals(unit.getBytes(), ByteSize.parse("1 " + unit.getSymbol()).toBytes());
        assertEquals(unit.getBytes(), ByteSize.parse("1.0 " + unit.getSymbol()).toBytes());
        assertThrows(IllegalArgumentException.class, () -> ByteSize.parse("1,0 " + unit.getSymbol()));
        assertThrows(IllegalArgumentException.class, () -> ByteSize.parse("1 " + unit.name().toLowerCase(Locale.ROOT)));
        assertThrows(IllegalArgumentException.class, () -> ByteSize.parse("1 " + unit.getSymbol().toLowerCase(Locale.ROOT)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "B", "BYTES", "+", "-", "+B", "- B", " 1B", "1B ", "1 ", "1  B", "1\tB", "1\nB", "1\rB", "1B\n",
        "1\u00a0B", "1\u2003B", "1\u0000B", "1 2B", "+ 1B", "1 KILO BYTES", "1 K i B", ".5MB", "1e3B", "1E3B", "1,000B", "1_000B",
        ".", ".5 MiB", "+.5 KiB", "-.5 kB", "1.", "1. MiB", "1..5MB", "1.5.0 MB", "1.-5MB", "1.+5 MB", "1 .5MB", "1. 5MB", "1.5  MB", " 1.5 MB",
        "1.5 MB ", "1.5\tMB", "1.5\nMB", "1.5\u00a0MB", "1,5 MB", "1.5e3B", "1.5E+3 B", "1.5_0MB", "1.\u0665MB", "1.\uff15MB",
        "1\u066b5 MB", "1.5KB", "1.5 kib", "1.5 Mi", "1.5X", "0.0 ZB", "1.5 bit",
        "0x10B", "--1B", "++1B", "+-1B", "1B2", "1B!", "1B 2B", "1ZB", "1BYTE", "1bytes", "1kilobytes", "1b", "1KB", "1kb", "1Kib", "1kIB",
        "\u0661B", "\uff11B", "\u22121B", "\uff0b1B", "1K\u0130B", "1\u0085B", "1B\u2028", "1B\r\n", "0XB", "0 bytes", "-0KB", "+0 ZB", "1NOTAUNITX"})
    void testParseInvalid(final String text) {
        assertThrowsExactly(IllegalArgumentException.class, () -> ByteSize.parse(text));
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -1, 0, 1, Long.MAX_VALUE})
    void testParseLeadingZeros(final long bytes) {
        final String magnitude = repeat('0', 32) + BigInteger.valueOf(bytes).abs();
        final String amount = (bytes < 0 ? "-" : "") + magnitude;
        for (final String suffix : new String[] {"", "B", " B", "BYTES", " BYTES"}) {
            assertEquals(bytes, ByteSize.parse(amount + suffix).toBytes());
            if (bytes >= 0) {
                assertEquals(bytes, ByteSize.parse("+" + amount + suffix).toBytes());
            }
        }
    }

    @Test
    void testParseNull() {
        assertThrows(NullPointerException.class, () -> ByteSize.parse(null));
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 21, 1000})
    void testParseTooManyIntegerDigits(final int digits) {
        final String magnitude = "1" + repeat('0', digits - 1);
        for (final String padding : new String[] {"", repeat('0', 32)}) {
            for (final String sign : new String[] {"", "+", "-"}) {
                for (final String suffix : new String[] {"", "B", " B", "BYTES", " BYTES", "KiB", " KIBIBYTES"}) {
                    final String text = sign + padding + magnitude + suffix;
                    assertThrowsExactly(IllegalArgumentException.class, () -> ByteSize.parse(text), text);
                    final String decimal = sign + padding + magnitude + ".0" + suffix;
                    assertThrowsExactly(IllegalArgumentException.class, () -> ByteSize.parse(decimal), decimal);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 11, 1000})
    void testParseTooManyUnitLetters(final int letters) {
        final String unit = "KILOBYTES" + repeat('X', letters - 9);
        for (final String amount : new String[] {"0", "1", "+1", "-1", "1.5", "-0.0"}) {
            for (final String separator : new String[] {"", " "}) {
                final String text = amount + separator + unit;
                assertThrowsExactly(IllegalArgumentException.class, () -> ByteSize.parse(text), text);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testParseToString(final long bytes) {
        final ByteSize size = ByteSize.ofBytes(bytes);
        assertEquals(size, ByteSize.parse(size.toString()));
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testParseUnits(final ByteUnit unit) {
        for (final String suffix : new String[] {unit.name(), " " + unit.name(), unit.getSymbol(), " " + unit.getSymbol()}) {
            for (final long amount : new long[] {-7, -1, 0, 1, 7}) {
                final long expected = BigInteger.valueOf(amount).multiply(BigInteger.valueOf(unit.getBytes())).longValueExact();
                assertEquals(expected, ByteSize.parse(amount + suffix).toBytes(), amount + suffix);
                if (amount >= 0) {
                    assertEquals(expected, ByteSize.parse("+" + amount + suffix).toBytes(), "+" + amount + suffix);
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "+0", "-0", "000", "+000", "-000", "00000000000000000000", "+00000000000000000000", "-00000000000000000000",
        "0.0", "-0.0", "+000.000", "-000.000"})
    void testParseZero(final String amount) {
        assertSame(ByteSize.ZERO, ByteSize.parse(amount));
        for (final ByteUnit unit : ByteUnit.values()) {
            for (final String suffix : new String[] {unit.name(), " " + unit.name(), unit.getSymbol(), " " + unit.getSymbol()}) {
                assertSame(ByteSize.ZERO, ByteSize.parse(amount + suffix), amount + suffix);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testPrecisionBoundaries(final ByteUnit unit) {
        for (final long bytes : boundaryByteCounts().toArray()) {
            assertOfMatchesBigInteger(bytes, unit);
            assertConversions(ByteSize.ofBytes(bytes), unit);
        }
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testSamplesAgainstBigInteger(final ByteUnit unit) {
        // A fixed seed makes failures reproducible and gives every unit the same full-width samples.
        final Random random = new Random(0xDA7A51E);
        for (int i = 0; i < 256; i++) {
            final long bytes = random.nextLong();
            assertConversions(ByteSize.ofBytes(bytes), unit);
            assertOfMatchesBigInteger(bytes, unit);
            // Scale the sample into the representable range so large units also exercise successful construction.
            assertOfMatchesBigInteger(bytes / unit.getBytes(), unit);
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testSerialization(final long bytes) throws IOException, ClassNotFoundException {
        final ByteSize size = ByteSize.ofBytes(bytes);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
            out.writeObject(size);
        }
        final ByteSize copy;
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            copy = (ByteSize) in.readObject();
        }
        assertEquals(size, copy);
        assertEquals(size.hashCode(), copy.hashCode());
        assertEquals(0, size.compareTo(copy));
        assertEquals(bytes, copy.toBytes());
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testTo(final ByteUnit unit) {
        final long factor = unit.getBytes();
        for (final long bytes : new long[] {Long.MIN_VALUE, -factor - 1, -factor, -factor + 1, -1, 0, 1, factor - 1, factor, factor + 1, Long.MAX_VALUE}) {
            assertConversions(ByteSize.ofBytes(bytes), unit);
        }
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testToBetweenUnits(final ByteUnit source) {
        final BigInteger sourceBytes = BigInteger.valueOf(source.getBytes());
        for (final ByteUnit target : ByteUnit.values()) {
            final BigInteger targetBytes = BigInteger.valueOf(target.getBytes());
            // Include the smallest positive source amount that converts exactly, when its byte count fits in a long.
            final long step = targetBytes.divide(sourceBytes.gcd(targetBytes)).longValueExact();
            for (final long amount : new long[] {-step, -7, -1, 0, 1, 7, step}) {
                final BigInteger bytes = sourceBytes.multiply(BigInteger.valueOf(amount));
                if (bytes.bitLength() < Long.SIZE) {
                    final ByteSize size = ByteSize.of(amount, source);
                    assertEquals(bytes.longValueExact(), size.toBytes());
                    assertConversions(size, target);
                }
            }
        }
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "0, EXBIBYTES, 0",
        "100 B, KILOBYTES, 0.1",
        "1500 B, KILOBYTES, 1.5",
        "1500 B, KIBIBYTES, 1.46484375",
        "-1500 B, KIBIBYTES, -1.46484375",
        "1536 MiB, GIBIBYTES, 1.5",
        "1500 MB, KIBIBYTES, 1464843.75",
        "1 B, EXABYTES, 0.000000000000000001",
        "1 B, EXBIBYTES, 0.000000000000000000867361737988403547205962240695953369140625",
        "-9223372036854775808 B, EXBIBYTES, -8",
        "9223372036854775807 B, EXABYTES, 9.223372036854775807",
        "9223372036854775807 B, BYTES, 9223372036854775807"
    })
    // @formatter:on
    void testToBigDecimal(final String input, final ByteUnit unit, final String expected) {
        assertEquals(expected, ByteSize.parse(input).toBigDecimal(unit).toPlainString());
    }

    @ParameterizedTest
    @MethodSource("boundaryByteCounts")
    void testToBytesIntExact(final long bytes) {
        final ByteSize size = ByteSize.ofBytes(bytes);
        if (bytes >= Integer.MIN_VALUE && bytes <= Integer.MAX_VALUE) {
            assertEquals((int) bytes, size.toBytesIntExact());
        } else {
            assertThrows(ArithmeticException.class, size::toBytesIntExact);
        }
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testToConversionBoundaries(final ByteUnit unit) {
        // Check the extreme whole units that fit in a long byte count and both sides of each int limit in the target unit.
        final long minimum = Long.MIN_VALUE / unit.getBytes();
        final long maximum = Long.MAX_VALUE / unit.getBytes();
        for (final long amount : new long[] {minimum, Integer.MIN_VALUE - 1L, Integer.MIN_VALUE, Integer.MIN_VALUE + 1L,
            Integer.MAX_VALUE - 1L, Integer.MAX_VALUE, Integer.MAX_VALUE + 1L, maximum}) {
            if (amount < minimum || amount > maximum) {
                continue;
            }
            final long bytes = amount * unit.getBytes();
            assertConversions(ByteSize.ofBytes(bytes), unit);
            if (bytes > Long.MIN_VALUE) {
                assertConversions(ByteSize.ofBytes(bytes - 1), unit);
            }
            if (bytes < Long.MAX_VALUE) {
                assertConversions(ByteSize.ofBytes(bytes + 1), unit);
            }
        }
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "128 kB, KIBIBYTES, 125",
        "-125 KiB, KILOBYTES, -128",
        "1 MiB, KIBIBYTES, 1024",
        "-2048 B, KIBIBYTES, -2",
        "-8 EiB, EXBIBYTES, -8",
        "-9223372036854775808, BYTES, -9223372036854775808",
        "9223372036854775807, BYTES, 9223372036854775807"
    })
    // @formatter:on
    void testToExactExamples(final String input, final ByteUnit unit, final long expected) {
        final ByteSize size = ByteSize.parse(input);
        assertTrue(size.isMultipleOf(unit));
        assertEquals(expected, size.toExact(unit));
        assertEquals(size, ByteSize.of(expected, unit));
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "1 kB, KIBIBYTES, 0, 0",
        "-1 B, KIBIBYTES, 0, -1",
        "1536 B, KIBIBYTES, 1, 1",
        "-1536 B, KIBIBYTES, -1, -2",
        "-1500 B, KILOBYTES, -1, -2",
        "4 KiB, KILOBYTES, 4, 4",
        "-4 KiB, KILOBYTES, -4, -5"
    })
    // @formatter:on
    void testToFractionalUnits(final String input, final ByteUnit unit, final long truncated, final long floor) {
        final ByteSize size = ByteSize.parse(input);
        assertFalse(size.isMultipleOf(unit));
        assertThrows(ArithmeticException.class, () -> size.toExact(unit));
        assertThrows(ArithmeticException.class, () -> size.toIntExact(unit));
        assertEquals(truncated, size.to(unit, RoundingMode.DOWN));
        assertEquals(floor, size.to(unit, RoundingMode.FLOOR));
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = "BYTES", mode = Mode.EXCLUDE)
    void testToHalfUnitBoundaries(final ByteUnit unit) {
        // Include both signs and even and odd quotients. One byte on either side of half an EiB matters.
        for (long whole = 0; whole <= 3; whole++) {
            final long half = whole * unit.getBytes() + unit.getBytes() / 2;
            for (long bytes = half - 1; bytes <= half + 1; bytes++) {
                assertConversions(ByteSize.ofBytes(bytes), unit);
                assertConversions(ByteSize.ofBytes(-bytes), unit);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = {"KILOBYTES", "KIBIBYTES", "MEGABYTES", "MEBIBYTES", "GIGABYTES", "GIBIBYTES"})
    void testToIntChecksRangeAfterRounding(final ByteUnit unit) {
        // Only these units can have a fractional part at either int limit within the long byte range.
        final long factor = unit.getBytes();
        final ByteSize above = ByteSize.ofBytes(Integer.MAX_VALUE * factor + factor / 2);
        assertEquals(Integer.MAX_VALUE, above.toInt(unit, RoundingMode.HALF_DOWN));
        assertThrows(ArithmeticException.class, () -> above.toInt(unit, RoundingMode.HALF_EVEN));
        assertThrows(ArithmeticException.class, () -> above.toInt(unit, RoundingMode.CEILING));
        final ByteSize below = ByteSize.ofBytes(Integer.MIN_VALUE * factor - factor / 2);
        assertEquals(Integer.MIN_VALUE, below.toInt(unit, RoundingMode.HALF_EVEN));
        assertThrows(ArithmeticException.class, () -> below.toInt(unit, RoundingMode.HALF_UP));
        assertThrows(ArithmeticException.class, () -> below.toInt(unit, RoundingMode.FLOOR));
    }

    @Test
    void testToIntExactChecksTargetUnitRange() {
        final ByteSize size = ByteUnit.GIBIBYTES.of(2);
        assertTrue(size.isMultipleOf(ByteUnit.BYTES));
        assertEquals(2_147_483_648L, size.toExact(ByteUnit.BYTES));
        assertThrows(ArithmeticException.class, size::toBytesIntExact);
        assertThrows(ArithmeticException.class, () -> size.toIntExact(ByteUnit.BYTES));
        assertEquals(2048, size.toIntExact(ByteUnit.MEBIBYTES));
        assertEquals(Integer.MIN_VALUE, ByteUnit.GIBIBYTES.of(-2).toBytesIntExact());
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testToNullRoundingMode(final ByteUnit unit) {
        for (final ByteSize size : new ByteSize[] {ByteSize.ZERO, unit.of(1), ByteSize.ofBytes(-1)}) {
            assertThrows(NullPointerException.class, () -> size.to(unit, null));
            assertThrows(NullPointerException.class, () -> size.toInt(unit, null));
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -1, 0, 1, Long.MAX_VALUE})
    void testToNullUnit(final long bytes) {
        final ByteSize size = ByteSize.ofBytes(bytes);
        assertThrows(NullPointerException.class, () -> size.isMultipleOf(null));
        assertThrows(NullPointerException.class, () -> size.to(null, RoundingMode.DOWN));
        assertThrows(NullPointerException.class, () -> size.toBigDecimal(null));
        assertThrows(NullPointerException.class, () -> size.toExact(null));
        assertThrows(NullPointerException.class, () -> size.toInt(null, RoundingMode.DOWN));
        assertThrows(NullPointerException.class, () -> size.toIntExact(null));
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = {"KILOBYTES", "KIBIBYTES"})
    void testToRemainders(final ByteUnit unit) {
        // Exercise every signed remainder with both even and odd quotients for the smallest decimal and binary prefixes.
        final long limit = 2 * unit.getBytes();
        for (long bytes = 1 - limit; bytes < limit; bytes++) {
            assertConversions(ByteSize.ofBytes(bytes), unit);
        }
    }

    // @formatter:off
    @ParameterizedTest
    @CsvSource({
        "-9223372036854775808, -9223372036854775808B",
        "-1024, -1024B",
        "0, 0B",
        "1024, 1024B",
        "9223372036854775807, 9223372036854775807B"
    })
    // @formatter:on
    void testToString(final long bytes, final String expected) {
        assertEquals(expected, ByteSize.ofBytes(bytes).toString());
    }

    @Test
    @WritesDefaultLocale
    void testToStringIndependentOfLocale() {
        final Locale defaultLocale = Locale.getDefault();
        final Locale displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
        final Locale formatLocale = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"));
            for (final long bytes : boundaryByteCounts().toArray()) {
                assertEquals(BigInteger.valueOf(bytes).toString() + "B", ByteSize.ofBytes(bytes).toString());
            }
            assertEquals("1000000B", ByteSize.of(1, ByteUnit.MEGABYTES).toString());
            assertEquals("1048576B", ByteSize.of(1, ByteUnit.MEBIBYTES).toString());
        } finally {
            // Restore the category-specific defaults after the general default, which resets both categories.
            Locale.setDefault(defaultLocale);
            Locale.setDefault(Locale.Category.DISPLAY, displayLocale);
            Locale.setDefault(Locale.Category.FORMAT, formatLocale);
        }
    }

    @Test
    void testToStringIndependentOfUnit() {
        assertEquals("1000B", ByteSize.of(1, ByteUnit.KILOBYTES).toString());
        assertEquals("1024B", ByteSize.of(1, ByteUnit.KIBIBYTES).toString());
        assertEquals("1000000B", ByteSize.of(1000, ByteUnit.KILOBYTES).toString());
        assertEquals("1000000B", ByteSize.of(1, ByteUnit.MEGABYTES).toString());
    }

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testZero(final ByteUnit unit) {
        assertFalse(ByteSize.ZERO.isPositive());
        assertTrue(ByteSize.ZERO.isMultipleOf(unit));
        assertEquals(0, ByteSize.ZERO.toBytes());
        assertEquals(0, ByteSize.ZERO.toBytesIntExact());
        assertEquals(0, ByteSize.ZERO.to(unit, RoundingMode.DOWN));
        assertEquals(0, ByteSize.ZERO.toExact(unit));
        assertEquals(0, ByteSize.ZERO.toIntExact(unit));
        assertSame(ByteSize.ZERO, ByteSize.of(0, unit));
        assertSame(ByteSize.ZERO, ByteSize.ofBytes(0));
    }
}
