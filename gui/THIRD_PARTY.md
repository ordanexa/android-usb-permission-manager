# Third-party dependencies (GUI preview)

The original standalone CLI and new GUI source retain the repository's MIT notice.
The linked libraries have their own licenses. This experimental build is for device
testing; a durable signed public APK release requires a separate license and
dependency audit, including native components and complete notices.

- LibADB Android 3.1.1: Apache-2.0 option (also GPL-3.0-or-later), copyright Muntashir Al-Islam. Source: https://github.com/MuntashirAkon/libadb-android/tree/3.1.1
- SPAKE2 Java / Android 2.2.1: LGPL-3.0, transitive dependency. Source: https://github.com/MuntashirAkon/spake2-java
- Conscrypt Android 2.5.3: Apache-2.0; native BoringSSL notices also apply. Source: https://github.com/google/conscrypt/tree/2.5.3
- Bouncy Castle Java 1.81: Bouncy Castle license, source: https://github.com/bcgit/bc-java
- AndroidX and JUnit: see Gradle dependency metadata and upstream licenses.

No restriction on modifying/rebuilding the GUI or replacing its libraries.
Build sources and dependency coordinates are public in this repository.
