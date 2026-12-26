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

/**
 * Provides immutable data sizes in bytes and bits with support for comparisons, conversions, and arithmetic.
 *
 * <p>
 * Use {@link org.apache.commons.units.ByteSize} for whole bytes and {@link org.apache.commons.units.BitSize} when individual bits matter.
 * Both types are immutable and store signed {@code long} counts. A negative count can represent a decrease in size.
 * </p>
 *
 * <h2>Whole bytes</h2>
 *
 * <p>
 * {@link org.apache.commons.units.ByteUnit} distinguishes decimal units from binary units. For example, one kilobyte ({@code kB}) is 1,000 bytes
 * and one kibibyte ({@code KiB}) is 1,024 bytes.
 * </p>
 *
 * <p>
 * Use {@link org.apache.commons.units.ByteUnit#of(long) ByteUnit.of(long)} for a whole number of units
 * or {@link org.apache.commons.units.ByteSize#parse(CharSequence)} when reading text.
 * Parsing accepts fractional amounts that represent whole bytes. For example, {@code "1.5 MiB"} represents 1,572,864 bytes,
 * while {@code "1.5 B"} causes an {@link java.lang.ArithmeticException}. Parsing never rounds.
 * </p>
 *
 * <p>
 * Compare sizes directly when checking a limit. For example, a 4 KiB block exceeds a 4 kB limit by 96 bytes, even though both sizes
 * round down to 4 whole kilobytes.
 * </p>
 *
 * <pre>{@code
 * ByteSize limit = ByteSize.parse("4 kB");
 * ByteSize block = ByteUnit.KIBIBYTES.of(4);
 * boolean exceedsLimit = block.compareTo(limit) > 0;       // true
 * int bytes = block.toBytesIntExact();                     // 4096
 * block.to(ByteUnit.KILOBYTES, RoundingMode.FLOOR);        // 4
 * boolean whole = block.isMultipleOf(ByteUnit.KILOBYTES);  // false
 * }</pre>
 *
 * <p>
 * Use {@link org.apache.commons.units.ByteSize#toBytes()} for an exact byte count.
 * Use {@link org.apache.commons.units.ByteSize#toExact(ByteUnit)} when the result must be a whole number of units without losing any bytes.
 * In the example above, {@link org.apache.commons.units.ByteSize#isMultipleOf(ByteUnit)} returns {@code false} and
 * {@code block.toExact(ByteUnit.KILOBYTES)} throws {@link java.lang.ArithmeticException} because 96 bytes would be discarded.
 * </p>
 *
 * <p>
 * Use {@link org.apache.commons.units.ByteSize#toBigDecimal(ByteUnit)} to keep the fractional part.
 * To round to a whole number of units, pass a {@link java.math.RoundingMode} to
 * {@link org.apache.commons.units.ByteSize#to(ByteUnit, java.math.RoundingMode) ByteSize.to(ByteUnit, RoundingMode)}.
 * For example, 4 KiB is exactly 4.096 kB. Storing that block in 1 kB chunks requires five chunks.
 * </p>
 *
 * <pre>{@code
 * ByteSize block = ByteUnit.KIBIBYTES.of(4);
 * block.toBigDecimal(ByteUnit.KILOBYTES).toPlainString();  // "4.096"
 * ByteSize.parse("4.096 kB").equals(block);                // true
 * block.to(ByteUnit.KILOBYTES, RoundingMode.CEILING);      // 5
 * }</pre>
 *
 * <p>
 * For APIs that take an {@code int}, use {@link org.apache.commons.units.ByteSize#toBytesIntExact()} for bytes or
 * {@link org.apache.commons.units.ByteSize#toIntExact(ByteUnit)} for another unit.
 * If rounding is acceptable, {@link org.apache.commons.units.ByteSize#toInt(ByteUnit, java.math.RoundingMode) ByteSize.toInt(ByteUnit, RoundingMode)}
 * checks the range after rounding. A positive size can round to zero, so check the rounded count if the API requires a positive value.
 * </p>
 *
 * <h2>Formatting byte sizes</h2>
 *
 * <p>
 * For 128,000 bytes, {@link org.apache.commons.units.ByteSize#toBinaryUnitString()} returns {@code "125 KiB"} and
 * {@link org.apache.commons.units.ByteSize#toDecimalUnitString()} returns {@code "128 kB"}.
 * Each method chooses the largest unit in its family that divides a nonzero byte count exactly. Both return {@code "0 B"} for zero.
 * {@link org.apache.commons.units.ByteSize#toString()} always uses bytes, in this example {@code "128000B"}.
 * All three representations parse back to the same size with {@link org.apache.commons.units.ByteSize#parse(CharSequence)}.
 * </p>
 *
 * <h2>Bits and partial bytes</h2>
 *
 * <p>
 * Use {@link org.apache.commons.units.BitSize#ofBits(long)} for a known bit count. To convert a {@code ByteSize} to bits,
 * use {@link org.apache.commons.units.BitSize#from(ByteSize)}, which throws {@link java.lang.ArithmeticException}
 * if the bit count exceeds the range of a {@code long}.
 * </p>
 *
 * <p>
 * For a nonnegative bit count, call {@link org.apache.commons.units.BitSize#toBytes(java.math.RoundingMode) BitSize.toBytes(RoundingMode)}
 * with {@link java.math.RoundingMode#CEILING} for storage or {@link java.math.RoundingMode#FLOOR} for complete bytes.
 * For example, 28 bits require four bytes of storage but contain only three complete bytes.
 * {@link org.apache.commons.units.BitSize#toByteSizeExact()} throws {@code ArithmeticException} in this case.
 * </p>
 *
 * <h2>Arithmetic</h2>
 *
 * <p>
 * Add or subtract sizes of the same type with {@code plus} and {@code minus}. The result has the same type as the operands.
 * Dividing two sizes of the same type gives a unitless {@code long} count.
 * Use {@link org.apache.commons.units.ByteSize#dividedByExact(ByteSize)} when a memory budget must divide evenly into buffers.
 * To count how many complete buffers fit when some space may remain, use
 * {@link org.apache.commons.units.ByteSize#dividedBy(ByteSize, java.math.RoundingMode) ByteSize.dividedBy(ByteSize, RoundingMode)}
 * with {@link java.math.RoundingMode#FLOOR} for a nonnegative budget and a positive buffer size.
 * </p>
 *
 * <pre>{@code
 * ByteSize budget = ByteUnit.MEBIBYTES.of(1536);
 * ByteSize buffer = ByteUnit.KIBIBYTES.of(64);
 * budget.dividedByExact(buffer);  // 24576
 * ByteSize remaining = budget.minus(ByteSize.ofBytes(1));
 * remaining.dividedBy(buffer, RoundingMode.FLOOR);  // 24575
 * remaining.dividedByExact(buffer);                 // throws ArithmeticException
 * }</pre>
 *
 * <p>
 * All four operations throw {@link java.lang.ArithmeticException} on overflow. Both division methods also throw this exception
 * for a zero divisor.
 * </p>
 *
 * @since 1.0.0
 */
package org.apache.commons.units;
