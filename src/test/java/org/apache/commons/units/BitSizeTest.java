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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Random;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests {@link BitSize} conversions between bits and whole bytes.
 *
 * <p>
 * Compares every rounding mode with the result of dividing the bit count by eight using {@link BigDecimal}.
 * Cases include negative counts, ties, and values that overflow an {@code int} only after rounding.
 * </p>
 */
class BitSizeTest {

    /**
     * Checks all byte conversions against an exact decimal quotient, including rounding before narrowing to int.
     *
     * @param bits The signed bit count.
     */
    private static void assertByteConversions(final long bits) {
        final BitSize size = BitSize.ofBits(bits);
        final BigDecimal bytes = BigDecimal.valueOf(bits).divide(BigDecimal.valueOf(Byte.SIZE));
        final boolean aligned = bytes.scale() == 0;
        assertEquals(aligned, size.isByteAligned(), size::toString);
        if (aligned) {
            assertEquals(bytes.longValueExact(), size.toBytesExact());
            assertEquals(ByteSize.ofBytes(bytes.longValueExact()), size.toByteSizeExact());
            assertEquals(size, BitSize.from(size.toByteSizeExact()));
            if (bytes.longValueExact() >= Integer.MIN_VALUE && bytes.longValueExact() <= Integer.MAX_VALUE) {
                assertEquals(bytes.intValueExact(), size.toBytesIntExact());
            } else {
                assertThrows(ArithmeticException.class, size::toBytesIntExact);
            }
        } else {
            assertThrows(ArithmeticException.class, size::toBytesExact);
            assertThrows(ArithmeticException.class, size::toBytesIntExact);
            assertThrows(ArithmeticException.class, size::toByteSizeExact);
        }
        for (final RoundingMode mode : RoundingMode.values()) {
            final String message = size + " with " + mode;
            if (!aligned && mode == RoundingMode.UNNECESSARY) {
                assertThrows(ArithmeticException.class, () -> size.toBytes(mode), message);
                assertThrows(ArithmeticException.class, () -> size.toBytesInt(mode), message);
                assertThrows(ArithmeticException.class, () -> size.toByteSize(mode), message);
            } else {
                final long expected = bytes.setScale(0, mode).longValueExact();
                assertEquals(expected, size.toBytes(mode), message);
                assertEquals(ByteSize.ofBytes(expected), size.toByteSize(mode), message);
                if (expected >= Integer.MIN_VALUE && expected <= Integer.MAX_VALUE) {
                    assertEquals((int) expected, size.toBytesInt(mode), message);
                } else {
                    assertThrows(ArithmeticException.class, () -> size.toBytesInt(mode), message);
                }
            }
        }
    }

    /**
     * Supplies all remainders for even and odd quotients near zero and the bit and byte conversion boundaries.
     *
     * @return The distinct bit counts.
     */
    private static LongStream boundaryBitCounts() {
        final LongStream limits = LongStream.range(0, 16).flatMap(i -> LongStream.of(Long.MIN_VALUE + i, Long.MAX_VALUE - i));
        final LongStream centers = LongStream.of(0, Integer.MIN_VALUE, Integer.MAX_VALUE, (long) Integer.MIN_VALUE * Byte.SIZE,
                (long) Integer.MAX_VALUE * Byte.SIZE, -(1L << 53), 1L << 53);
        return LongStream.concat(limits, centers.flatMap(center -> LongStream.rangeClosed(center - 16, center + 16))).distinct().sorted();
    }

    @ParameterizedTest
    @MethodSource("boundaryBitCounts")
    void testBitCount(final long bits) {
        final BitSize size = BitSize.ofBits(bits);
        assertEquals(bits, size.toBits());
        assertEquals(bits < 0, size.isNegative());
        assertEquals(bits > 0, size.isPositive());
        assertEquals(bits == 0, size.isZero());
        assertEquals(bits + "bit", size.toString());
        if (bits >= Integer.MIN_VALUE && bits <= Integer.MAX_VALUE) {
            assertEquals((int) bits, size.toBitsIntExact());
        } else {
            assertThrows(ArithmeticException.class, size::toBitsIntExact);
        }
    }

    @ParameterizedTest
    @MethodSource("boundaryBitCounts")
    void testByteConversionsAtBoundaries(final long bits) {
        assertByteConversions(bits);
    }

    @Test
    void testByteConversionsFullWidthSamples() {
        final Random random = new Random(0xB17512E);
        for (int i = 0; i < 256; i++) {
            assertByteConversions(random.nextLong());
        }
    }

    @Test
    void testCompareToAndEquals() {
        final BitSize size = BitSize.ofBits(24);
        final BitSize equal = BitSize.ofBytes(3);
        assertEquals(size, size);
        assertEquals(size, equal);
        assertEquals(equal, size);
        assertEquals(size.hashCode(), equal.hashCode());
        assertEquals(0, size.compareTo(equal));
        assertNotEquals(size, BitSize.ofBits(25));
        assertNotEquals(size, BitSize.ofBits(-24));
        assertNotEquals(size, BitSize.ofBits((1L << 32) + 24));
        assertNotEquals(size, null);
        assertNotEquals(size, "24bit");
        assertNotEquals(size, ByteSize.ofBytes(3));
        assertNotEquals(ByteSize.ofBytes(3), size);
        assertThrows(NullPointerException.class, () -> size.compareTo(null));
    }

    @ParameterizedTest
    @CsvSource({
        "-9223372036854775808, 9223372036854775807",
        "-9223372036854775808, -9223372036854775807",
        "-1, 0",
        "0, 1",
        "27, 28",
        "9007199254740992, 9007199254740993",
        "9223372036854775806, 9223372036854775807"
    })
    void testCompareToOrdersByIndividualBits(final long first, final long second) {
        final BitSize lower = BitSize.ofBits(first);
        final BitSize upper = BitSize.ofBits(second);
        assertTrue(lower.compareTo(upper) < 0);
        assertTrue(upper.compareTo(lower) > 0);
        assertNotEquals(lower, upper);
    }

    @Test
    void testFromByteSize() {
        assertEquals(BitSize.ofBits(8000), BitSize.from(ByteSize.parse("1 kB")));
        assertEquals(BitSize.ofBits(8192), BitSize.from(ByteSize.parse("1 KiB")));
        assertEquals(8_388_608, BitSize.from(ByteSize.parse("1 MiB")).toBitsIntExact());
        assertEquals(Long.MIN_VALUE, BitSize.from(ByteUnit.EXBIBYTES.of(-1)).toBits());
        assertThrows(ArithmeticException.class, () -> BitSize.from(ByteUnit.EXBIBYTES.of(1)));
        assertThrows(NullPointerException.class, () -> BitSize.from(null));
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -9, -1, 0, 1, 8, Long.MAX_VALUE})
    void testNullRoundingMode(final long bits) {
        final BitSize size = BitSize.ofBits(bits);
        assertThrows(NullPointerException.class, () -> size.toBytes(null));
        assertThrows(NullPointerException.class, () -> size.toBytesInt(null));
        assertThrows(NullPointerException.class, () -> size.toByteSize(null));
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, Long.MIN_VALUE / Byte.SIZE - 1, Long.MIN_VALUE / Byte.SIZE, Long.MIN_VALUE / Byte.SIZE + 1,
        -1, 0, 1, Long.MAX_VALUE / Byte.SIZE - 1, Long.MAX_VALUE / Byte.SIZE, Long.MAX_VALUE / Byte.SIZE + 1, Long.MAX_VALUE})
    void testOfBytes(final long bytes) {
        final BigInteger bits = BigInteger.valueOf(bytes).multiply(BigInteger.valueOf(Byte.SIZE));
        final ByteSize size = ByteSize.ofBytes(bytes);
        if (bits.bitLength() < Long.SIZE) {
            final BitSize value = BitSize.ofBytes(bytes);
            assertEquals(bits.longValueExact(), value.toBits());
            assertEquals(value, BitSize.from(size));
            assertEquals(bytes, value.toBytesExact());
            assertEquals(size, value.toByteSizeExact());
        } else {
            assertThrows(ArithmeticException.class, () -> BitSize.ofBytes(bytes));
            assertThrows(ArithmeticException.class, () -> BitSize.from(size));
        }
    }

    @Test
    void testPackedRowAndCompleteBytes() {
        final BitSize row = BitSize.ofBits(7 * 4);
        assertFalse(row.isByteAligned());
        assertEquals(4, row.toBytesInt(RoundingMode.CEILING));
        assertEquals(3, row.toBytes(RoundingMode.FLOOR));
        assertEquals(ByteSize.ofBytes(4), row.toByteSize(RoundingMode.CEILING));
        assertThrows(ArithmeticException.class, row::toByteSizeExact);
        assertEquals(28, row.toBits());
    }

    @Test
    void testRoundingUpCanExceedBitRange() {
        final BitSize maximum = BitSize.ofBits(Long.MAX_VALUE);
        final ByteSize roundedUp = maximum.toByteSize(RoundingMode.CEILING);
        assertEquals(ByteUnit.EXBIBYTES.of(1), roundedUp);
        assertThrows(ArithmeticException.class, () -> BitSize.from(roundedUp));
        final ByteSize roundedDown = maximum.toByteSize(RoundingMode.FLOOR);
        assertEquals(Long.MAX_VALUE - 7, BitSize.from(roundedDown).toBits());
    }

    @ParameterizedTest
    @ValueSource(longs = {Long.MIN_VALUE, -9, 0, 1, 8, 28, Long.MAX_VALUE})
    void testSerialization(final long bits) throws IOException, ClassNotFoundException {
        final BitSize size = BitSize.ofBits(bits);
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
            out.writeObject(size);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            final BitSize copy = (BitSize) in.readObject();
            assertEquals(size, copy);
            assertEquals(size.hashCode(), copy.hashCode());
            assertEquals(0, size.compareTo(copy));
            assertEquals(bits, copy.toBits());
        }
    }

    @Test
    void testToBytesIntChecksRangeAfterRounding() {
        final BitSize above = BitSize.ofBits((long) Integer.MAX_VALUE * Byte.SIZE + 1);
        assertThrows(ArithmeticException.class, above::toBitsIntExact);
        assertEquals(Integer.MAX_VALUE, above.toBytesInt(RoundingMode.DOWN));
        assertThrows(ArithmeticException.class, () -> above.toBytesInt(RoundingMode.UP));
        final BitSize below = BitSize.ofBits((long) Integer.MIN_VALUE * Byte.SIZE - 1);
        assertEquals(Integer.MIN_VALUE, below.toBytesInt(RoundingMode.CEILING));
        assertThrows(ArithmeticException.class, () -> below.toBytesInt(RoundingMode.FLOOR));
    }

    @ParameterizedTest
    @EnumSource(RoundingMode.class)
    void testZero(final RoundingMode mode) {
        assertSame(BitSize.ZERO, BitSize.ofBits(0));
        assertSame(BitSize.ZERO, BitSize.ofBytes(0));
        assertSame(BitSize.ZERO, BitSize.from(ByteSize.ZERO));
        assertTrue(BitSize.ZERO.isByteAligned());
        assertSame(ByteSize.ZERO, BitSize.ZERO.toByteSize(mode));
        assertSame(ByteSize.ZERO, BitSize.ZERO.toByteSizeExact());
    }
}
