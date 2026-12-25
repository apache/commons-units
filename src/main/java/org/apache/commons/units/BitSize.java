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
import java.math.RoundingMode;
import java.util.Objects;

/**
 * An immutable, signed count of bits.
 *
 * <p>
 * Use {@code BitSize} when individual bits matter, for example when sizing a packed image row or a Bloom filter.
 * A negative count can represent a decrease in size. Equality, hashing, and natural ordering depend only on the signed bit count.
 * </p>
 *
 * <h2>Converting bits to bytes</h2>
 *
 * <p>
 * Seven pixels at four bits per pixel require 28 bits. Round up to allocate enough space for the packed row.
 * Round down to count the complete bytes available to read from a stream with the same number of bits.
 * </p>
 *
 * <pre>{@code
 * BitSize size = BitSize.ofBits(7 * 4);
 * size.toBytesInt(RoundingMode.CEILING);  // 4
 * size.toBytes(RoundingMode.FLOOR);       // 3
 * size.isByteAligned();                   // false
 * size.toBytesExact();                    // throws ArithmeticException
 * }</pre>
 *
 * <p>
 * For an exact conversion, use {@link #toBytesExact()} for a {@code long}, {@link #toBytesIntExact()} for an {@code int}, or
 * {@link #toByteSizeExact()} for a {@link ByteSize}. All three throw {@link ArithmeticException} for a partial byte.
 * Use {@link #isByteAligned()} to check for a whole number of bytes before converting.
 * </p>
 *
 * <h2>Converting between BitSize and ByteSize</h2>
 *
 * <p>
 * Use {@link #from(ByteSize)} to convert whole bytes to bits. To compare a {@code BitSize} with a {@link ByteSize},
 * convert both to the same type first. Values of different types are unequal even when they represent the same amount of data.
 * </p>
 *
 * <pre>{@code
 * ByteSize block = ByteUnit.KIBIBYTES.of(1);
 * BitSize bits = BitSize.from(block);
 * bits.toBits();                         // 8192
 * bits.equals(block);                    // false
 * bits.toByteSizeExact().equals(block);  // true
 * }</pre>
 *
 * <p>
 * Both types store a signed {@code long} count. One exbibyte (1 EiB) fits in a {@code ByteSize} but equals 2<sup>63</sup> bits,
 * one more than {@link Long#MAX_VALUE}. Rounding {@code Long.MAX_VALUE} bits up to whole bytes gives 1 EiB, so converting that
 * result back to a {@code BitSize} throws {@link ArithmeticException}.
 * </p>
 *
 * @since 1.0.0
 * @see ByteSize
 */
public final class BitSize implements Comparable<BitSize>, Serializable {

    /** A size of zero bits. */
    public static final BitSize ZERO = new BitSize(0);

    private static final long serialVersionUID = 1L;

    /**
     * Converts a byte size to a bit size.
     *
     * <p>
     * The byte count must be between -2<sup>60</sup> and 2<sup>60</sup> - 1, inclusive.
     * For example, -1 EiB converts to {@link Long#MIN_VALUE} bits, but 1 EiB exceeds the range by one bit.
     * </p>
     *
     * @param size The byte size, not null.
     * @return The bit size, not null.
     * @throws ArithmeticException if the bit count overflows a {@code long}.
     * @throws NullPointerException if {@code size} is null.
     * @see #ofBytes(long)
     * @see #toByteSizeExact()
     */
    public static BitSize from(final ByteSize size) {
        return ofBytes(Objects.requireNonNull(size, "size").toBytes());
    }

    /**
     * Creates a bit size from a bit count.
     *
     * @param bits The bit count, positive, zero, or negative.
     * @return The bit size, not null.
     * @see #toBits()
     */
    public static BitSize ofBits(final long bits) {
        return bits == 0 ? ZERO : new BitSize(bits);
    }

    /**
     * Creates a bit size by multiplying the byte count by eight.
     *
     * @param bytes The byte count, positive, zero, or negative.
     * @return The bit size, not null.
     * @throws ArithmeticException if the bit count overflows a {@code long}.
     * @see #from(ByteSize)
     * @see #toBytesExact()
     */
    public static BitSize ofBytes(final long bytes) {
        return ofBits(Math.multiplyExact(bytes, Byte.SIZE));
    }

    /** The bit count. */
    private final long bits;

    /**
     * Constructs a bit size.
     *
     * @param bits The bit count.
     */
    private BitSize(final long bits) {
        this.bits = bits;
    }

    /**
     * Compares this size with another by bit count.
     *
     * @param other The other size, not null.
     * @return A negative integer, zero, or a positive integer if this size is less than, equal to, or greater than the other size.
     * @throws NullPointerException if {@code other} is null.
     */
    @Override
    public int compareTo(final BitSize other) {
        return Long.compare(bits, Objects.requireNonNull(other, "other").bits);
    }

    /**
     * Tests whether another object is a bit size with the same bit count.
     *
     * @param obj The object to compare with, may be null.
     * @return Whether the object is an equal bit size.
     */
    @Override
    public boolean equals(final Object obj) {
        return this == obj || obj instanceof BitSize && bits == ((BitSize) obj).bits;
    }

    /**
     * Gets the hash code of the bit count.
     *
     * @return The hash code.
     */
    @Override
    public int hashCode() {
        return Long.hashCode(bits);
    }

    /**
     * Tests whether the bit count is a multiple of eight, including zero and negative multiples.
     *
     * @return Whether {@link #toBytesExact()} can convert this size without rounding.
     */
    public boolean isByteAligned() {
        return bits % Byte.SIZE == 0;
    }

    /**
     * Tests whether this size is negative.
     *
     * @return Whether the bit count is less than zero.
     */
    public boolean isNegative() {
        return bits < 0;
    }

    /**
     * Tests whether this size is positive.
     *
     * @return Whether the bit count is greater than zero.
     */
    public boolean isPositive() {
        return bits > 0;
    }

    /**
     * Tests whether this size is zero.
     *
     * @return Whether the bit count is zero.
     */
    public boolean isZero() {
        return bits == 0;
    }

    /**
     * Gets the signed bit count.
     *
     * @return The bit count, positive, zero, or negative.
     * @see #toBitsIntExact()
     */
    public long toBits() {
        return bits;
    }

    /**
     * Gets the signed bit count as an {@code int}, checking for overflow.
     *
     * @return The bit count.
     * @throws ArithmeticException if the bit count is outside the range of an {@code int}.
     * @see #toBits()
     */
    public int toBitsIntExact() {
        return Math.toIntExact(bits);
    }

    /**
     * Converts this size to whole bytes using the given rounding mode.
     *
     * <p>
     * Divides the bit count by eight and rounds the quotient to an integer. For nonnegative sizes, use {@link RoundingMode#CEILING}
     * for the minimum storage needed to hold all bits or {@link RoundingMode#FLOOR} to count complete bytes.
     * For negative sizes, {@link RoundingMode#DOWN} truncates toward zero and {@code FLOOR} rounds toward negative infinity.
     * </p>
     *
     * <pre>{@code
     * BitSize change = BitSize.ofBits(-9);
     * change.toBytes(RoundingMode.DOWN);   // -1
     * change.toBytes(RoundingMode.FLOOR);  // -2
     * }</pre>
     *
     * @param roundingMode How to handle a partial byte, not null.
     * @return The rounded byte count.
     * @throws ArithmeticException if rounding is necessary and the mode is {@link RoundingMode#UNNECESSARY}.
     * @throws NullPointerException if {@code roundingMode} is null.
     * @see #toByteSize(RoundingMode)
     * @see #toBytesExact()
     * @see #toBytesInt(RoundingMode)
     */
    public long toBytes(final RoundingMode roundingMode) {
        Objects.requireNonNull(roundingMode, "roundingMode");
        final long whole = bits / Byte.SIZE;
        final long remainder = bits % Byte.SIZE;
        if (remainder == 0) {
            return whole;
        }
        // Adjust the quotient, since adding to the bit count or taking its absolute value can overflow.
        final long awayFromZero = whole + Long.signum(remainder);
        final long fraction = Math.abs(remainder);
        switch (roundingMode) {
        case DOWN:
            return whole;
        case UP:
            return awayFromZero;
        case CEILING:
            return remainder > 0 ? awayFromZero : whole;
        case FLOOR:
            return remainder < 0 ? awayFromZero : whole;
        case HALF_DOWN:
            return fraction > Byte.SIZE / 2 ? awayFromZero : whole;
        case HALF_EVEN:
            if (fraction == Byte.SIZE / 2) {
                return whole % 2 == 0 ? whole : awayFromZero;
            }
            return fraction > Byte.SIZE / 2 ? awayFromZero : whole;
        case HALF_UP:
            return fraction >= Byte.SIZE / 2 ? awayFromZero : whole;
        case UNNECESSARY:
        default:
            throw new ArithmeticException("Cannot convert " + this + " exactly to bytes");
        }
    }

    /**
     * Converts this size to whole bytes without rounding.
     *
     * <p>
     * Equivalent to {@code toBytes(RoundingMode.UNNECESSARY)}.
     * </p>
     *
     * @return The exact byte count.
     * @throws ArithmeticException if this size includes a partial byte.
     * @see #isByteAligned()
     * @see #toByteSizeExact()
     * @see #toBytes(RoundingMode)
     * @see #toBytesIntExact()
     */
    public long toBytesExact() {
        return toBytes(RoundingMode.UNNECESSARY);
    }

    /**
     * Converts this size to whole bytes and checks that the rounded result fits in an {@code int}.
     *
     * <p>
     * The range check applies to the byte count after rounding. For example, a size of {@link Integer#MAX_VALUE} bytes plus
     * one bit fits in an {@code int} when rounded down to bytes. Rounding up requires one more byte.
     * </p>
     *
     * <pre>{@code
     * BitSize size = BitSize.ofBits(8L * Integer.MAX_VALUE + 1);
     * size.toBytesInt(RoundingMode.FLOOR);    // Integer.MAX_VALUE
     * size.toBytesInt(RoundingMode.CEILING);  // throws ArithmeticException
     * }</pre>
     *
     * @param roundingMode How to handle a partial byte, not null.
     * @return The rounded byte count.
     * @throws ArithmeticException if rounding is necessary and the mode is {@link RoundingMode#UNNECESSARY}, or the result overflows an {@code int}.
     * @throws NullPointerException if {@code roundingMode} is null.
     * @see #toBytes(RoundingMode)
     * @see #toBytesIntExact()
     */
    public int toBytesInt(final RoundingMode roundingMode) {
        return Math.toIntExact(toBytes(roundingMode));
    }

    /**
     * Converts this size to an {@code int} byte count without rounding.
     *
     * @return The exact byte count.
     * @throws ArithmeticException if this size includes a partial byte or the byte count overflows an {@code int}.
     * @see #toBytesExact()
     * @see #toBytesInt(RoundingMode)
     */
    public int toBytesIntExact() {
        return toBytesInt(RoundingMode.UNNECESSARY);
    }

    /**
     * Converts this size to a {@link ByteSize} using the given rounding mode.
     *
     * <p>
     * Equivalent to {@code ByteSize.ofBytes(toBytes(roundingMode))}. The result retains only the rounded byte count.
     * For example, storing 28 bits in four bytes leaves four bits unused.
     * </p>
     *
     * <pre>{@code
     * BitSize payload = BitSize.ofBits(28);
     * ByteSize storage = payload.toByteSize(RoundingMode.CEILING);
     * storage.toBytes();               // 4
     * BitSize.from(storage).toBits();  // 32
     * }</pre>
     *
     * <p>
     * Rounding up can produce a valid {@code ByteSize} that exceeds the range of {@link #from(ByteSize)}.
     * For example, rounding {@link Long#MAX_VALUE} bits up gives 1 EiB.
     * </p>
     *
     * @param roundingMode How to handle a partial byte, not null.
     * @return The byte size, not null.
     * @throws ArithmeticException if rounding is necessary and the mode is {@link RoundingMode#UNNECESSARY}.
     * @throws NullPointerException if {@code roundingMode} is null.
     * @see #toBytes(RoundingMode)
     * @see #toByteSizeExact()
     */
    public ByteSize toByteSize(final RoundingMode roundingMode) {
        return ByteSize.ofBytes(toBytes(roundingMode));
    }

    /**
     * Converts this size to a {@link ByteSize} without rounding.
     *
     * <p>
     * Equivalent to {@code toByteSize(RoundingMode.UNNECESSARY)}. Use {@link #toBytesExact()} for a {@code long} byte count.
     * </p>
     *
     * @return The exact byte size, not null.
     * @throws ArithmeticException if this size includes a partial byte.
     * @see #from(ByteSize)
     * @see #isByteAligned()
     * @see #toByteSize(RoundingMode)
     */
    public ByteSize toByteSizeExact() {
        return toByteSize(RoundingMode.UNNECESSARY);
    }

    /**
     * Formats the signed bit count followed by {@code bit}, independently of the locale.
     *
     * <p>
     * {@link ByteSize#parse(CharSequence)} accepts byte units only and rejects this format.
     * </p>
     *
     * @return The bit count with its unit symbol, for example {@code 28bit}.
     */
    @Override
    public String toString() {
        return bits + "bit";
    }
}
