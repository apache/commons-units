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
 * Provides types for representing, comparing, and converting data sizes in bytes or bits.
 *
 * <p>
 * Use {@link ByteSize} for whole bytes and {@link BitSize} when individual bits matter. Both types are immutable and
 * store signed {@code long} counts. A negative count can represent a decrease in size.
 * </p>
 *
 * <h2>Whole bytes</h2>
 *
 * <p>
 * {@link ByteUnit} distinguishes decimal units from binary units. For example, one kilobyte ({@code kB}) is 1,000 bytes
 * and one kibibyte ({@code KiB}) is 1,024 bytes.
 * </p>
 *
 * <p>
 * Create a size with {@link ByteUnit#of(long)} when the unit is known or {@link ByteSize#parse(CharSequence)} when reading text.
 * Compare sizes directly when checking a limit. For example, a 4 KiB block exceeds a 4 kB limit by 96 bytes, even though both sizes convert to
 * 4 whole kilobytes.
 * </p>
 *
 * <pre>{@code
 * ByteSize limit = ByteSize.parse("4 kB");
 * ByteSize block = ByteUnit.KIBIBYTES.of(4);
 * boolean exceedsLimit = block.compareTo(limit) > 0;       // true
 * int bytes = block.toBytesIntExact();                     // 4096
 * long kilobytes = block.to(ByteUnit.KILOBYTES);           // 4
 * boolean whole = block.isMultipleOf(ByteUnit.KILOBYTES);  // false
 * }</pre>
 *
 * <p>
 * Use {@link ByteSize#toBytes()} for an exact byte count or {@link ByteSize#to(ByteUnit)} to count whole units, truncating toward zero.
 * Use {@link ByteSize#toExact(ByteUnit)} when every byte must be accounted for. In the example above, {@link ByteSize#isMultipleOf(ByteUnit)}
 * returns {@code false} and {@code block.toExact(ByteUnit.KILOBYTES)} throws {@link ArithmeticException} because 96 bytes would be discarded.
 * </p>
 *
 * <p>
 * For APIs that take an {@code int}, use {@link ByteSize#toBytesIntExact()} for bytes or {@link ByteSize#toIntExact(ByteUnit)} for another unit.
 * Both methods check that the result fits in an {@code int}. Use {@link ByteSize#isPositive()} when the API also requires a size greater than zero.
 * </p>
 *
 * <h2>Bits and partial bytes</h2>
 *
 * <p>
 * Use {@link BitSize#ofBits(long)} for a known bit count. To convert a {@code ByteSize} to bits, use {@link BitSize#from(ByteSize)},
 * which throws {@link ArithmeticException} if the bit count exceeds the range of a {@code long}.
 * </p>
 *
 * <p>
 * For a nonnegative bit count, call {@link BitSize#toBytes(java.math.RoundingMode)} with {@link java.math.RoundingMode#CEILING}
 * for storage or {@link java.math.RoundingMode#FLOOR} for complete bytes. For example, 28 bits require four bytes of storage
 * but contain only three complete bytes. {@link BitSize#toByteSizeExact()} throws {@code ArithmeticException} in this case.
 * </p>
 *
 * @since 1.0.0
 */
package org.apache.commons.units;
