<!--
 Licensed to the Apache Software Foundation (ASF) under one or more
 contributor license agreements.  See the NOTICE file distributed with
 this work for additional information regarding copyright ownership.
 The ASF licenses this file to You under the Apache License, Version 2.0
 (the "License"); you may not use this file except in compliance with
 the License.  You may obtain a copy of the License at

      https://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an "AS IS" BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
-->

# Apache Commons Units

Apache Commons Units represents data sizes as signed counts of bytes or bits. It requires Java 8 or later and has no runtime dependencies.

## Whole bytes

Use [ByteSize](apidocs/org/apache/commons/units/ByteSize.html) for whole bytes and
[ByteUnit](apidocs/org/apache/commons/units/ByteUnit.html) to specify a unit such as a kilobyte or kibibyte.

```java
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize.parse("2 kB").toBytes();                      // 2000
ByteSize.parse("2 KiB").toBytes();                     // 2048
ByteSize.of(1, ByteUnit.MEBIBYTES).toBytes();          // 1048576
ByteSize.parse("128 kB").toExact(ByteUnit.KIBIBYTES);  // 125

ByteSize buffer = ByteUnit.KIBIBYTES.of(64);
buffer.isPositive();                      // true
buffer.isMultipleOf(ByteUnit.KILOBYTES);  // false
buffer.toBytesIntExact();                 // 65536
buffer.toIntExact(ByteUnit.KIBIBYTES);    // 64
```

Unit symbols are case-sensitive. Decimal prefixes use powers of 1000 and binary prefixes use powers of 1024.

`ByteSize.parse` accepts a signed decimal integer and an optional unit. An omitted unit means bytes.
The parser ignores leading zeros when counting digits. It throws `IllegalArgumentException` for more than 19 significant digits
and `NumberFormatException` for a 19-digit amount outside the `long` range, such as `9223372036854775808`.
If the amount fits in a `long` but the byte count overflows, as in `8 EiB`, `ByteSize.parse`, `ByteSize.of`, and `ByteUnit.of`
throw `ArithmeticException`.

## Converting to whole or fractional units

A memory budget of 1,536 MiB holds one complete 1 GiB buffer. Storing 1,536 MiB of data takes two 1 GiB blocks.
The same size is exactly 1.5 GiB.

```java
import java.math.RoundingMode;
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize size = ByteUnit.MEBIBYTES.of(1536);
size.isMultipleOf(ByteUnit.GIBIBYTES);                  // false
size.to(ByteUnit.GIBIBYTES, RoundingMode.FLOOR);        // 1
size.toInt(ByteUnit.GIBIBYTES, RoundingMode.CEILING);   // 2
size.toBigDecimal(ByteUnit.GIBIBYTES).toPlainString();  // "1.5"

ByteSize change = ByteSize.ofBytes(-1500);
change.to(ByteUnit.KILOBYTES, RoundingMode.DOWN);   // -1
change.to(ByteUnit.KILOBYTES, RoundingMode.FLOOR);  // -2
```

- To reject partial units, use `toExact(unit)` for a `long` or `toIntExact(unit)` for an `int`. Both throw `ArithmeticException` when
  converting 1,536 MiB to whole GiB because 512 MiB would be left over. Use `isMultipleOf(unit)` to check divisibility first.
- To round, use `to(unit, roundingMode)` for a `long` or `toInt(unit, roundingMode)` for an `int`. Both require an explicit `RoundingMode`.
  Use `DOWN` to truncate toward zero, `FLOOR` to round toward negative infinity, or `UNNECESSARY` to reject a partial unit.
- `toIntExact(unit)` and `toInt(unit, roundingMode)` also throw `ArithmeticException` if the result in the requested unit exceeds the
  `int` range. `toInt` checks the range after rounding. `toBytesIntExact()` checks the original byte count.
- `toBigDecimal(unit)` preserves every byte because all supported unit sizes are powers of 10 or powers of 2.

`ByteSize.parse("1536 MiB")` accepts the original integer amount. It rejects `"1.5 GiB"` because the amount is fractional.
The `BigDecimal` returned by `toBigDecimal(unit)` carries no unit.

## Formatting byte sizes

Use `toBinaryUnitString()` for binary units and `toDecimalUnitString()` for decimal units.
For a nonzero size, each method chooses the largest unit in its family that divides the byte count exactly.
For example, `toBinaryUnitString()` writes the 1.5 GiB budget above as `1536 MiB`.
Both methods use bytes when no larger unit divides the count exactly and return `0 B` for zero.

```java
import org.apache.commons.units.ByteSize;

ByteSize size = ByteSize.parse("64 KiB");
size.toBinaryUnitString();                                // "64 KiB"
size.toDecimalUnitString();                               // "65536 B"
size.toString();                                          // "65536B"
ByteSize.parse(size.toBinaryUnitString()).equals(size);   // true
ByteSize.parse(size.toDecimalUnitString()).equals(size);  // true
```

Both methods put one ASCII space between the amount and the unit symbol.
`toString()` always writes the byte count followed immediately by `B`.
All three formats use ASCII decimal digits without leading zeros. Only negative amounts have a sign (`-`).
The output is locale-independent and parses back to the original size with `ByteSize.parse`.

| Bytes | `toBinaryUnitString()` | `toDecimalUnitString()` | `toString()` |
| ---: | --- | --- | --- |
| 0 | `0 B` | `0 B` | `0B` |
| 1,536 | `1536 B` | `1536 B` | `1536B` |
| 128,000 | `125 KiB` | `128 kB` | `128000B` |
| 1,048,576 | `1 MiB` | `1048576 B` | `1048576B` |
| -65,536 | `-64 KiB` | `-65536 B` | `-65536B` |

## Bits and partial bytes

Use [BitSize](apidocs/org/apache/commons/units/BitSize.html) when individual bits matter.
For example, a packed row of seven pixels at four bits per pixel needs 28 bits.
Round up to allocate space for the row. Round down to count how many complete bytes you can read from 28 bits.

```java
import java.math.RoundingMode;
import org.apache.commons.units.BitSize;
import org.apache.commons.units.ByteSize;

BitSize row = BitSize.ofBits(7 * 4);
ByteSize storage = row.toByteSize(RoundingMode.CEILING);
storage.toBytes();                 // 4 bytes of storage
BitSize.from(storage).toBits();    // 32 bits of capacity
row.toBytes(RoundingMode.FLOOR);   // 3 complete bytes
row.isByteAligned();               // false
row.toString();                    // "28bit"
```

Use `toBytesExact()` for a `long` byte count or `toByteSizeExact()` for a `ByteSize`.
Both throw `ArithmeticException` for this row because 28 bits include a partial byte.

`BitSize.from(byteSize)` converts whole bytes to bits. It throws `ArithmeticException` if the bit count exceeds the range
of a signed `long`. For example, 1 EiB fits in a `ByteSize` but exceeds the maximum `BitSize` by one bit.

`ByteSize.parse` accepts byte units only and rejects the text `28bit` returned by `row.toString()`.

## Arithmetic

Arithmetic requires two `ByteSize` values or two `BitSize` values. `plus` and `minus` return a size of the same type.
`dividedBy` and `dividedByExact` return a unitless `long` count.

For example, use `toExact(ByteUnit.KIBIBYTES)` to express a memory budget in KiB.
Use `dividedByExact(buffer)` to count 64 KiB buffers when the budget must divide evenly.

```java
import java.math.RoundingMode;
import org.apache.commons.units.BitSize;
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize budget = ByteUnit.MEBIBYTES.of(1536);
ByteSize buffer = ByteUnit.KIBIBYTES.of(64);
budget.toExact(ByteUnit.KIBIBYTES);  // 1572864
budget.dividedByExact(buffer);       // 24576

ByteSize header = ByteSize.ofBytes(32);
ByteSize payload = ByteUnit.KIBIBYTES.of(1);
ByteSize total = header.plus(payload);
total.toBytes();                      // 1056
total.minus(header).equals(payload);  // true

BitSize word = BitSize.ofBits(32);
BitSize sample = BitSize.ofBits(12);
word.dividedBy(sample, RoundingMode.FLOOR);    // 2
word.dividedBy(sample, RoundingMode.CEILING);  // 3
```

Two complete 12-bit samples fit in 32 bits. Storing 32 bits in 12-bit groups takes three groups.
`word.dividedByExact(sample)` throws `ArithmeticException` because 8 bits remain.
It is equivalent to `word.dividedBy(sample, RoundingMode.UNNECESSARY)`.

Both operands may be negative. For example, dividing 5 bytes by -2 bytes gives -2 with `DOWN` and -3 with `FLOOR`.
All four methods throw `ArithmeticException` on overflow, including division of `Long.MIN_VALUE` by -1.
Both division methods throw `ArithmeticException` for a zero divisor.

## Further reading

See the [package documentation](apidocs/org/apache/commons/units/package-summary.html) for the full API
and the [unit table](apidocs/org/apache/commons/units/ByteUnit.html) for the byte units accepted by `ByteSize.parse`.

[Read the component proposal.](proposal.md)
