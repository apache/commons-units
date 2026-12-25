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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

/**
 * Tests the symbol and byte count of each {@link ByteUnit}.
 *
 * <p>
 * Checks the smallest and largest amounts that fit in a signed {@code long} byte count and verifies that
 * {@link ByteUnit#of(long)} rejects amounts beyond those limits.
 * </p>
 */
class ByteUnitTest {

    @ParameterizedTest
    @EnumSource(ByteUnit.class)
    void testOf(final ByteUnit unit) {
        assertSame(ByteSize.ZERO, unit.of(0));
        final long factor = unit.getBytes();
        for (final long amount : new long[] {Long.MIN_VALUE / factor, -1, 1, Long.MAX_VALUE / factor}) {
            final ByteSize size = unit.of(amount);
            assertEquals(Math.multiplyExact(amount, factor), size.toBytes());
            assertEquals(amount, size.toExact(unit));
        }
    }

    @ParameterizedTest
    @EnumSource(value = ByteUnit.class, names = "BYTES", mode = Mode.EXCLUDE)
    void testOfOverflow(final ByteUnit unit) {
        final long minimum = Long.MIN_VALUE / unit.getBytes();
        final long maximum = Long.MAX_VALUE / unit.getBytes();
        assertThrows(ArithmeticException.class, () -> unit.of(minimum - 1));
        assertThrows(ArithmeticException.class, () -> unit.of(maximum + 1));
        assertThrows(ArithmeticException.class, () -> unit.of(Long.MIN_VALUE));
        assertThrows(ArithmeticException.class, () -> unit.of(Long.MAX_VALUE));
    }

    @ParameterizedTest
    @CsvSource({
        "BYTES, 1, B",
        "KILOBYTES, 1000, kB",
        "MEGABYTES, 1000000, MB",
        "GIGABYTES, 1000000000, GB",
        "TERABYTES, 1000000000000, TB",
        "PETABYTES, 1000000000000000, PB",
        "EXABYTES, 1000000000000000000, EB",
        "KIBIBYTES, 1024, KiB",
        "MEBIBYTES, 1048576, MiB",
        "GIBIBYTES, 1073741824, GiB",
        "TEBIBYTES, 1099511627776, TiB",
        "PEBIBYTES, 1125899906842624, PiB",
        "EXBIBYTES, 1152921504606846976, EiB"
    })
    void testUnits(final ByteUnit unit, final long bytes, final String symbol) {
        assertEquals(bytes, unit.getBytes());
        assertEquals(symbol, unit.getSymbol());
    }
}
