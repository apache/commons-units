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

Apache Commons Units represents data sizes as signed byte counts. It requires Java 8 or later and has no runtime dependencies.

```java
import org.apache.commons.units.DataSize;
import org.apache.commons.units.DataUnit;

DataSize.parse("2 kB").toBytes();                      // 2000
DataSize.parse("2 KiB").toBytes();                     // 2048
DataSize.of(1, DataUnit.MEBIBYTES).toBytes();          // 1048576
DataSize.ofBytes(-1500).to(DataUnit.KILOBYTES);        // -1
DataSize.parse("128 kB").toExact(DataUnit.KIBIBYTES);  // 125

DataSize buffer = DataUnit.KIBIBYTES.of(64);
buffer.isPositive();                      // true
buffer.isMultipleOf(DataUnit.KILOBYTES);  // false
buffer.toBytesIntExact();                 // 65536
buffer.toIntExact(DataUnit.KIBIBYTES);    // 64
```

Unit symbols are case-sensitive. Decimal prefixes use powers of 1000 and binary prefixes use powers of 1024.

- Use `to(unit)` to count whole units, truncating toward zero. Use `isMultipleOf(unit)` to check whether the size is a whole number of units.
- Use `toExact(unit)` for a `long` result or `toIntExact(unit)` for an `int` result when every byte must be preserved.
  Use `toBytesIntExact()` for an `int` byte count. Exact conversions throw `ArithmeticException` if they would discard bytes or overflow the result type.

`DataSize.parse` ignores leading zeros when counting digits. It throws `IllegalArgumentException` for more than 19 digits
and `NumberFormatException` for a 19-digit amount outside the `long` range, such as `9223372036854775808`.
If the amount fits in a `long` but the byte count overflows, as in `8 EiB`, `DataSize.parse`, `DataSize.of`, and `DataUnit.of`
throw `ArithmeticException`.

See the [package documentation](apidocs/org/apache/commons/units/package-summary.html) for the full API
and the [unit table](apidocs/org/apache/commons/units/DataUnit.html) for supported symbols.

[Read the original proposal.](proposal.md)
