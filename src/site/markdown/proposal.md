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

# Subject: [proposal] New component: Apache Commons Units

*This copy uses the current type names. See the [original proposal on the Commons developer mailing list](https://lists.apache.org/thread.html/bf8z78qq2xxt948h70j4ohxgzgc154y3).*

Hi all,

I would like to propose a new component called Apache Commons Units.

The initial code would come (and be removed) from the unreleased `org.apache.commons.lang3.unit` package in Commons Lang.
Commons Units would start with two types.

- `ByteSize`, an immutable value type representing a signed count of bytes.
- `ByteUnit`, an enumeration of byte units with decimal and binary prefixes (kB, KiB, MB, MiB, etc.).

Neither type is currently used elsewhere in Commons Lang.

I would like to reuse these types in Commons Compress, Commons Imaging, and potentially other Commons components.

One motivation for creating a separate component is to allow future adoption without introducing a runtime dependency on Commons Lang.

I considered moving these types to Commons IO, but I think data sizes and units have applications beyond the IO domain.

I propose the following:

- **Component name:** Apache Commons Units
- **Maven coordinates:** `org.apache.commons:commons-units`
- **Java package:** `org.apache.commons.units`
- **Minimum Java version:** 8
- **Runtime dependencies:** None

The component could grow to include other measurement-related value types as needs arise, or remain limited to these two types.
I have no immediate plans to create a general-purpose measurement framework.

The main trade-off is the overhead of maintaining another Commons component for what is initially a small API.

Since these types have not yet been released, now seems like a good time to decide where they belong.

WDYT?

Gary
