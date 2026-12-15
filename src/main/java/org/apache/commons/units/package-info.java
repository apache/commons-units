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
 * Provides types for representing, parsing, comparing, and converting data sizes.
 *
 * <p>
 * {@link DataSize} stores an immutable, signed {@code long} byte count. Use it for file sizes, memory limits, or changes in storage usage.
 * {@link DataUnit} distinguishes decimal units from binary units. For example, one kilobyte ({@code kB}) is 1,000 bytes and one kibibyte ({@code KiB})
 * is 1,024 bytes.
 * </p>
 *
 * <p>
 * Create a size with {@link DataUnit#of(long)} when the unit is known or {@link DataSize#parse(CharSequence)} when reading text.
 * Compare sizes directly when checking a limit. For example, a 4 KiB block exceeds a 4 kB limit by 96 bytes, even though both sizes convert to
 * 4 whole kilobytes.
 * </p>
 *
 * <pre>{@code
 * DataSize limit = DataSize.parse("4 kB");
 * DataSize block = DataUnit.KIBIBYTES.of(4);
 * boolean exceedsLimit = block.compareTo(limit) > 0;       // true
 * int bytes = block.toBytesIntExact();                     // 4096
 * long kilobytes = block.to(DataUnit.KILOBYTES);           // 4
 * boolean whole = block.isMultipleOf(DataUnit.KILOBYTES);  // false
 * }</pre>
 *
 * <p>
 * Use {@link DataSize#toBytes()} for an exact byte count or {@link DataSize#to(DataUnit)} to count whole units, truncating toward zero.
 * Use {@link DataSize#toExact(DataUnit)} when every byte must be accounted for. In the example above, {@link DataSize#isMultipleOf(DataUnit)}
 * returns {@code false} and {@code block.toExact(DataUnit.KILOBYTES)} throws {@link ArithmeticException} because 96 bytes would be discarded.
 * </p>
 *
 * <p>
 * For APIs that take an {@code int}, use {@link DataSize#toBytesIntExact()} for bytes or {@link DataSize#toIntExact(DataUnit)} for another unit.
 * Both methods check that the result fits in an {@code int}. Use {@link DataSize#isPositive()} when the API also requires a size greater than zero.
 * </p>
 *
 * @since 1.0.0
 */
package org.apache.commons.units;
