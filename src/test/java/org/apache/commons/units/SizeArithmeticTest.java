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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Random;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Checks the arithmetic of {@link ByteSize} and {@link BitSize} against arbitrary-precision results.
 */
class SizeArithmeticTest {

    /**
     * Checks sums, differences, and all integer quotients for the same counts in each type.
     *
     * @param left The first count.
     * @param right The second count.
     */
    private static void assertArithmetic(final long left, final long right) {
        final ByteSize bytes = ByteSize.ofBytes(left);
        final ByteSize otherBytes = ByteSize.ofBytes(right);
        final BitSize bits = BitSize.ofBits(left);
        final BitSize otherBits = BitSize.ofBits(right);
        final String context = left + " and " + right;
        final BigInteger x = BigInteger.valueOf(left);
        final BigInteger y = BigInteger.valueOf(right);
        final BigInteger sum = x.add(y);
        if (sum.bitLength() < Long.SIZE) {
            assertEquals(sum.longValueExact(), bytes.plus(otherBytes).toBytes(), context);
            assertEquals(sum.longValueExact(), bits.plus(otherBits).toBits(), context);
        } else {
            assertThrows(ArithmeticException.class, () -> bytes.plus(otherBytes), context);
            assertThrows(ArithmeticException.class, () -> bits.plus(otherBits), context);
        }
        final BigInteger difference = x.subtract(y);
        if (difference.bitLength() < Long.SIZE) {
            assertEquals(difference.longValueExact(), bytes.minus(otherBytes).toBytes(), context);
            assertEquals(difference.longValueExact(), bits.minus(otherBits).toBits(), context);
        } else {
            assertThrows(ArithmeticException.class, () -> bytes.minus(otherBytes), context);
            assertThrows(ArithmeticException.class, () -> bits.minus(otherBits), context);
        }
        final BigDecimal dividend = BigDecimal.valueOf(left);
        final BigDecimal divisor = BigDecimal.valueOf(right);
        for (final RoundingMode mode : RoundingMode.values()) {
            final String message = left + " / " + right + " with " + mode;
            final long expected;
            try {
                expected = dividend.divide(divisor, 0, mode).longValueExact();
            } catch (final ArithmeticException ex) {
                assertThrows(ArithmeticException.class, () -> bytes.dividedBy(otherBytes, mode), message);
                assertThrows(ArithmeticException.class, () -> bits.dividedBy(otherBits, mode), message);
                if (mode == RoundingMode.UNNECESSARY) {
                    assertThrows(ArithmeticException.class, () -> bytes.dividedByExact(otherBytes), message);
                    assertThrows(ArithmeticException.class, () -> bits.dividedByExact(otherBits), message);
                }
                continue;
            }
            assertEquals(expected, bytes.dividedBy(otherBytes, mode), message);
            assertEquals(expected, bits.dividedBy(otherBits, mode), message);
            if (mode == RoundingMode.UNNECESSARY) {
                assertEquals(expected, bytes.dividedByExact(otherBytes), message);
                assertEquals(expected, bits.dividedByExact(otherBits), message);
            }
        }
        assertEquals(left, bytes.toBytes(), context);
        assertEquals(right, otherBytes.toBytes(), context);
        assertEquals(left, bits.toBits(), context);
        assertEquals(right, otherBits.toBits(), context);
    }

    /**
     * Supplies signed counts at the limits of a long and around every power of two.
     *
     * @return The boundary counts.
     */
    private static LongStream boundaryCounts() {
        final LongStream powers = LongStream.rangeClosed(0, 62).flatMap(exponent -> {
            final long value = 1L << exponent;
            return LongStream.of(value - 1, value, value + 1, -value - 1, -value, -value + 1);
        });
        return LongStream.concat(powers, LongStream.of(Long.MIN_VALUE, Long.MIN_VALUE + 1, Long.MAX_VALUE - 1, Long.MAX_VALUE)).distinct();
    }

    @Test
    void testAllSignedBytePairs() {
        // Every pair of signed 8-bit counts, including ties with even and odd quotients of both signs.
        for (int left = Byte.MIN_VALUE; left <= Byte.MAX_VALUE; left++) {
            for (int right = Byte.MIN_VALUE; right <= Byte.MAX_VALUE; right++) {
                assertArithmetic(left, right);
            }
        }
    }

    @Test
    void testBitSizeExamples() {
        final BitSize header = BitSize.ofBits(8);
        final BitSize data = BitSize.ofBits(24);
        final BitSize packet = header.plus(data);
        assertEquals(BitSize.ofBytes(4), packet);
        assertEquals(data, packet.minus(header));
        final BitSize sample = BitSize.ofBits(12);
        assertEquals(2, data.dividedByExact(sample));
        assertEquals(2, packet.dividedBy(sample, RoundingMode.FLOOR));
        assertEquals(3, packet.dividedBy(sample, RoundingMode.CEILING));
        assertThrows(ArithmeticException.class, () -> packet.dividedByExact(sample));
    }

    @ParameterizedTest
    @MethodSource("boundaryCounts")
    void testBoundaries(final long count) {
        // Include the unique overflowing division and ties on both sides of zero for a Long.MIN_VALUE divisor.
        for (final long other : new long[] {Long.MIN_VALUE, Long.MIN_VALUE + 1, -3, -2, -1, 0, 1, 2, 3, Long.MAX_VALUE - 1, Long.MAX_VALUE}) {
            assertArithmetic(count, other);
            assertArithmetic(other, count);
        }
    }

    @Test
    void testByteSizeExamples() {
        final ByteSize header = ByteSize.ofBytes(512);
        final ByteSize payload = ByteUnit.KIBIBYTES.of(1);
        final ByteSize total = header.plus(payload);
        assertEquals(ByteSize.ofBytes(1536), total);
        assertEquals(payload, total.minus(header));
        assertEquals(24_576, ByteUnit.MEBIBYTES.of(1536).dividedByExact(ByteUnit.KIBIBYTES.of(64)));
        final ByteSize record = ByteSize.ofBytes(512);
        final ByteSize entry = ByteSize.ofBytes(1025);
        assertEquals(3, total.dividedByExact(record));
        assertEquals(2, entry.dividedBy(record, RoundingMode.FLOOR));
        assertEquals(3, entry.dividedBy(record, RoundingMode.CEILING));
        assertThrows(ArithmeticException.class, () -> entry.dividedByExact(record));
    }

    @Test
    void testFullWidthSamples() {
        final Random random = new Random(0x51AE);
        for (int i = 0; i < 512; i++) {
            assertArithmetic(random.nextLong(), random.nextLong());
        }
    }

    @Test
    void testNullArguments() {
        final ByteSize bytes = ByteSize.ofBytes(1);
        final BitSize bits = BitSize.ofBits(1);
        assertThrows(NullPointerException.class, () -> bytes.plus(null));
        assertThrows(NullPointerException.class, () -> bits.plus(null));
        assertThrows(NullPointerException.class, () -> bytes.minus(null));
        assertThrows(NullPointerException.class, () -> bits.minus(null));
        assertThrows(NullPointerException.class, () -> bytes.dividedByExact(null));
        assertThrows(NullPointerException.class, () -> bits.dividedByExact(null));
        assertThrows(NullPointerException.class, () -> bytes.dividedBy(null, RoundingMode.DOWN));
        assertThrows(NullPointerException.class, () -> bits.dividedBy(null, RoundingMode.DOWN));
        assertThrows(NullPointerException.class, () -> bytes.dividedBy(bytes, null));
        assertThrows(NullPointerException.class, () -> bits.dividedBy(bits, null));
    }

    @Test
    void testZeroResults() {
        final ByteSize bytes = ByteSize.ofBytes(Long.MIN_VALUE);
        final BitSize bits = BitSize.ofBits(Long.MIN_VALUE);
        assertSame(ByteSize.ZERO, bytes.minus(bytes));
        assertSame(BitSize.ZERO, bits.minus(bits));
        assertSame(ByteSize.ZERO, ByteSize.ofBytes(-1).plus(ByteSize.ofBytes(1)));
        assertSame(BitSize.ZERO, BitSize.ofBits(-1).plus(BitSize.ofBits(1)));
    }
}
