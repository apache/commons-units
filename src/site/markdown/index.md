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

Apache Commons Units provides immutable data sizes in bytes and bits with support for comparisons, conversions, and arithmetic.

## Introducing Commons Unit

Apache Commons Units requires Java 8 or later and has no runtime dependencies.

[ByteSize] counts whole bytes and [BitSize] counts individual bits.
Both types store signed `long` counts. A negative count can represent a decrease in size.
One byte contains eight bits, so a `BitSize` converts exactly to a `ByteSize` when its bit count is a multiple of eight.

Use the [ByteUnit] enum to specify a unit when creating or converting a `ByteSize`.
For example, `ByteUnit.KIBIBYTES.of(1)` creates a `ByteSize` of 1,024 bytes.
Converting that size with [`BitSize.from(byteSize)`][BitSize] gives 8,192 bits.

The decimal prefix **kilo** (`k`) means 1,000.[^bipm]
The binary prefix **kibi** (`Ki`) means 1,024.[^nist]
One kibibyte (`KiB`) therefore contains 24 more bytes than one kilobyte (`kB`).
Larger decimal units use powers of 1,000 and larger binary units use powers of 1,024.

Unit symbols follow the IEC conventions.[^iec]
`ByteSize.parse` matches them case-sensitively. For example, it accepts `kB` and `KiB` but rejects `KB`.

| Constant | Symbol | Power | Bytes per unit |
| --- | --- | --- | ---: |
| [`BYTES`](apidocs/org/apache/commons/units/ByteUnit.html#BYTES) | `B` | 2<sup>0</sup> | `1` |
| [`KILOBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#KILOBYTES) | `kB` | 10<sup>3</sup> | `1,000` |
| [`KIBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#KIBIBYTES) | `KiB` | 2<sup>10</sup> | `1,024` |
| [`MEGABYTES`](apidocs/org/apache/commons/units/ByteUnit.html#MEGABYTES) | `MB` | 10<sup>6</sup> | `1,000,000` |
| [`MEBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#MEBIBYTES) | `MiB` | 2<sup>20</sup> | `1,048,576` |
| [`GIGABYTES`](apidocs/org/apache/commons/units/ByteUnit.html#GIGABYTES) | `GB` | 10<sup>9</sup> | `1,000,000,000` |
| [`GIBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#GIBIBYTES) | `GiB` | 2<sup>30</sup> | `1,073,741,824` |
| [`TERABYTES`](apidocs/org/apache/commons/units/ByteUnit.html#TERABYTES) | `TB` | 10<sup>12</sup> | `1,000,000,000,000` |
| [`TEBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#TEBIBYTES) | `TiB` | 2<sup>40</sup> | `1,099,511,627,776` |
| [`PETABYTES`](apidocs/org/apache/commons/units/ByteUnit.html#PETABYTES) | `PB` | 10<sup>15</sup> | `1,000,000,000,000,000` |
| [`PEBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#PEBIBYTES) | `PiB` | 2<sup>50</sup> | `1,125,899,906,842,624` |
| [`EXABYTES`](apidocs/org/apache/commons/units/ByteUnit.html#EXABYTES) | `EB` | 10<sup>18</sup> | `1,000,000,000,000,000,000` |
| [`EXBIBYTES`](apidocs/org/apache/commons/units/ByteUnit.html#EXBIBYTES) | `EiB` | 2<sup>60</sup> | `1,152,921,504,606,846,976` |
[Bytes per unit]

## Creating and comparing byte sizes

Use [`ByteUnit.of(long)`][ByteUnit] for a whole number of units or [`ByteSize.parse(CharSequence)`][ByteSize] when reading text.
Use [`toBytes()`][ByteSize] for the exact byte count.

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

Compare sizes directly when checking a limit. A 4 KiB block exceeds a 4 kB limit by 96 bytes,
even though both sizes round down to 4 whole kilobytes.

```java
import java.math.RoundingMode;
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize limit = ByteSize.parse("4 kB");
ByteSize block = ByteUnit.KIBIBYTES.of(4);
boolean exceedsLimit = block.compareTo(limit) > 0;       // true
int bytes = block.toBytesIntExact();                     // 4096
block.to(ByteUnit.KILOBYTES, RoundingMode.FLOOR);        // 4
boolean whole = block.isMultipleOf(ByteUnit.KILOBYTES);  // false
```

`block.toExact(ByteUnit.KILOBYTES)` throws [`ArithmeticException`][ArithmeticException] because converting to whole kilobytes would discard 96 bytes.
The block is exactly 4.096 kB. Storing it in 1 kB chunks requires five chunks.

```java
import java.math.RoundingMode;
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize block = ByteUnit.KIBIBYTES.of(4);
block.toBigDecimal(ByteUnit.KILOBYTES).toPlainString();  // "4.096"
ByteSize.parse("4.096 kB").equals(block);                // true
block.to(ByteUnit.KILOBYTES, RoundingMode.CEILING);      // 5
```

## Parsing byte sizes

`ByteSize.parse` accepts a signed decimal amount and an optional unit. An omitted unit means bytes.
A fractional amount is valid when it represents a whole number of bytes in the `long` range. Parsing never rounds.

```java
import org.apache.commons.units.ByteSize;

ByteSize.parse("1.5 MiB").toBytes();   // 1572864
ByteSize.parse("-0.5KiB").toBytes();   // -512
ByteSize.parse("0.1 kB").toBytes();    // 100
ByteSize.parse("0.1 KiB");             // throws ArithmeticException
```

One tenth of a kilobyte is exactly 100 bytes. One tenth of a kibibyte is 102.4 bytes, so the last call fails.
The same rule applies without a unit. For example, `"1.0"` means one byte and `"1.5"` would require a partial byte.

Use ASCII digits and an optional leading `+` or `-`. Use a period as the decimal point, with digits on both sides.
The unit can be a case-sensitive symbol or enum constant name, with at most one ASCII space before it.
For example, `"1.5MiB"`, `"1.5 MiB"`, and `"1.5 MEBIBYTES"` are equivalent.
Other whitespace, grouping separators, and exponents are invalid.

The 19-digit limit applies only to the integer part, excluding leading zeros. Trailing zeros in the fractional part are ignored.
Without a decimal point, the amount must fit in a `long` before unit conversion. In all cases, the final byte count must fit in a `long`.

| Input | Exception | Reason |
| --- | --- | --- |
| `.5 MiB` | `IllegalArgumentException` | A digit is required before the decimal point. |
| `1.5 KB` | `IllegalArgumentException` | The unit is unknown. Use `kB` or `KiB`. |
| `10000000000000000000` | `IllegalArgumentException` | The integer part has 20 digits. |
| `9223372036854775808` | `NumberFormatException` | The integer amount exceeds `Long.MAX_VALUE`. |
| `9223372036854775808.0` | `ArithmeticException` | The decimal amount converts to one byte more than `Long.MAX_VALUE`. |
| `8 EiB` | `ArithmeticException` | The unit conversion exceeds `Long.MAX_VALUE` by one byte. |
| `1.5 B` | `ArithmeticException` | The result contains a partial byte. |
[Parsing errors]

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

- To reject partial units, use [`toExact(unit)`][ByteSize] for a `long` or [`toIntExact(unit)`][ByteSize] for an `int`.
  Both throw `ArithmeticException` when converting 1,536 MiB to whole GiB because 512 MiB would be left over.
  Use [`isMultipleOf(unit)`][ByteSize] to check divisibility first.
- To round, use [`to(unit, roundingMode)`][ByteSize] for a `long` or [`toInt(unit, roundingMode)`][ByteSize] for an `int`.
  Both require an explicit [`RoundingMode`][RoundingMode].
  Use `DOWN` to truncate toward zero, `FLOOR` to round toward negative infinity, or `UNNECESSARY` to reject a partial unit.
- `toIntExact(unit)` and `toInt(unit, roundingMode)` also throw `ArithmeticException` if the result in the requested unit exceeds the
  `int` range. `toInt` checks the range after rounding.
  For APIs that take a byte count as an `int`, use [`toBytesIntExact()`][ByteSize] to check the original byte count.
  A positive size can round to zero, so check the rounded count if the API requires a positive value.
- [`toBigDecimal(unit)`][ByteSize] preserves every byte because all supported unit sizes are powers of 10 or powers of 2.

`ByteSize.parse("1536 MiB")` and `ByteSize.parse("1.5 GiB")` return equal sizes.
To save a size in a particular unit, use `BigDecimal.toPlainString()` to avoid exponent notation and append the unit symbol.
This preserves the exact size for every supported unit, even when expressing one byte in EiB takes 60 decimal places.

```java
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize size = ByteUnit.MEBIBYTES.of(1536);
ByteUnit unit = ByteUnit.GIBIBYTES;
String text = size.toBigDecimal(unit).toPlainString() + " " + unit.getSymbol();
ByteSize.parse(text).equals(size);  // true
```

## Formatting byte sizes

Use [`toBinaryUnitString()`][ByteSize] for binary units and [`toDecimalUnitString()`][ByteSize] for decimal units.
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
[`toString()`][ByteSize] always writes the byte count followed immediately by `B`.
All three formats use ASCII decimal digits without leading zeros. Only negative amounts have a sign (`-`).
The output is locale-independent and parses back to the original size with `ByteSize.parse`.

| Bytes | `toBinaryUnitString()` | `toDecimalUnitString()` | `toString()` |
| ---: | --- | --- | --- |
| 0 | `0 B` | `0 B` | `0B` |
| 1,536 | `1536 B` | `1536 B` | `1536B` |
| 128,000 | `125 KiB` | `128 kB` | `128000B` |
| 1,048,576 | `1 MiB` | `1048576 B` | `1048576B` |
| -65,536 | `-64 KiB` | `-65536 B` | `-65536B` |
[Byte size formats]

## Working with bits and partial bytes

Use [`BitSize.ofBits(long)`][BitSize] for a known bit count.
For a nonnegative count, call [`toBytes(RoundingMode)`][BitSize] with [`CEILING`][RoundingMode.CEILING]
to allocate storage or [`FLOOR`][RoundingMode.FLOOR] to count complete bytes.
For example, a packed row of seven pixels at four bits per pixel needs 28 bits.
The row requires four bytes of storage but contains only three complete bytes.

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

Use [`toBytesExact()`][BitSize] for a `long` byte count or [`toByteSizeExact()`][BitSize] for a `ByteSize`.
Both throw `ArithmeticException` for this row because 28 bits include a partial byte.

[`BitSize.from(byteSize)`][BitSize] converts whole bytes to bits. It throws `ArithmeticException` if the bit count exceeds the range
of a signed `long`. For example, 1 EiB fits in a `ByteSize` but exceeds the maximum `BitSize` by one bit.

`ByteSize.parse` accepts byte units only and rejects the text `28bit` returned by `row.toString()`.

## Performing arithmetic

Arithmetic requires two `ByteSize` values or two `BitSize` values. `plus` and `minus` return a size of the same type.
`dividedBy` and `dividedByExact` return a unitless `long` count.

For example, use `toExact(ByteUnit.KIBIBYTES)` to express a memory budget in KiB.
Use [`dividedByExact(buffer)`][ByteSize] to count 64 KiB buffers when the budget must divide evenly.
For a nonnegative budget and a positive buffer size, use [`dividedBy(buffer, RoundingMode.FLOOR)`][ByteSize]
to count how many complete buffers fit when some space may remain.

```java
import java.math.RoundingMode;
import org.apache.commons.units.BitSize;
import org.apache.commons.units.ByteSize;
import org.apache.commons.units.ByteUnit;

ByteSize budget = ByteUnit.MEBIBYTES.of(1536);
ByteSize buffer = ByteUnit.KIBIBYTES.of(64);
budget.toExact(ByteUnit.KIBIBYTES);  // 1572864
budget.dividedByExact(buffer);       // 24576

ByteSize remaining = budget.minus(ByteSize.ofBytes(1));
remaining.dividedBy(buffer, RoundingMode.FLOOR);  // 24575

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

After subtracting one byte from the budget, one fewer complete buffer fits.
`remaining.dividedByExact(buffer)` throws `ArithmeticException` because 65,535 bytes remain after allocating 24,575 buffers.

Two complete 12-bit samples fit in 32 bits. Storing 32 bits in 12-bit groups takes three groups.
`word.dividedByExact(sample)` throws `ArithmeticException` because 8 bits remain.
It is equivalent to `word.dividedBy(sample, RoundingMode.UNNECESSARY)`.

Both operands may be negative. For example, dividing 5 bytes by -2 bytes gives -2 with `DOWN` and -3 with `FLOOR`.
All four methods throw `ArithmeticException` on overflow, including division of `Long.MIN_VALUE` by -1.
Both division methods throw `ArithmeticException` for a zero divisor.

## Learning more

See the [package documentation](apidocs/org/apache/commons/units/package-summary.html) for the full API
and the [unit table][ByteUnit] for the byte units accepted by `ByteSize.parse`.

[Read the component proposal.](proposal.md)

[^bipm]: BIPM, [SI prefixes](https://www.bipm.org/en/measurement-units/si-prefixes).
[^nist]: NIST, [Prefixes for binary multiples](https://physics.nist.gov/cuu/Units/binary.html).
[^iec]: IEC, [Units and symbols](https://styleguide.iec.ch/?docs=iec/typographic/units-and-symbols).

[ArithmeticException]: https://docs.oracle.com/javase/8/docs/api/java/lang/ArithmeticException.html
[BitSize]: apidocs/org/apache/commons/units/BitSize.html
[ByteSize]: apidocs/org/apache/commons/units/ByteSize.html
[ByteUnit]: apidocs/org/apache/commons/units/ByteUnit.html
[RoundingMode]: https://docs.oracle.com/javase/8/docs/api/java/math/RoundingMode.html
[RoundingMode.CEILING]: https://docs.oracle.com/javase/8/docs/api/java/math/RoundingMode.html#CEILING
[RoundingMode.FLOOR]: https://docs.oracle.com/javase/8/docs/api/java/math/RoundingMode.html#FLOOR
