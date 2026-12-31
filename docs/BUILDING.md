# Build and verify BlockScanner

[BlockScanner](../README.md) · [Operator guide](OPERATIONS.md) · [Command reference](COMMANDS.md)

Each target compiles the shared command and scan code with one Minecraft adapter. The output is a separate Forge mod for that exact game version. Use the checked-in Gradle wrappers from the repository root.

## Toolchains

| Minecraft | Forge | Gradle wrapper | JDK running Gradle | Compilation target |
| --- | --- | --- | --- | --- |
| 1.16.5 | 36.2.42 | 8.8 | 17 | Java 8 |
| 1.18.2 | 40.3.12 | 8.8 | 17 | Java 17 |
| 26.3 | 66.1.14 | 9.7.1 | 25 | Java 25 |

Install the JDKs for the desired target. In particular, the 1.16.5 build needs JDK 17 to run Gradle and a discoverable JDK 8 for compilation. The first build downloads dependencies and prepares the mapped Minecraft classes. To check Gradle’s detected JDKs, run `.\gradlew.bat javaToolchains` under JDK 17.

## Build all three on Windows

```powershell
.\build-all.ps1
```

The script looks for `JAVA17_HOME` and `JAVA25_HOME`, then checks the standard Eclipse Adoptium installation directory. You can provide explicit paths instead.

```powershell
.\build-all.ps1 -Jdk17 'C:\Java\jdk-17' -Jdk25 'C:\Java\jdk-25'
```

After all builds pass, the script copies the three JARs into `build/release/` and prints SHA-256 hashes. Compare downloaded release files with the [published checksums](https://github.com/0xE69/blockscanner/releases/download/v1.1.0/SHA256SUMS.txt) using `Get-FileHash -Algorithm SHA256` in PowerShell.

## Build a single target

Set `JAVA_HOME` to JDK 17 for the root wrapper. Each ForgeGradle 6 target has its own project cache and output directory.

```powershell
.\gradlew.bat "-Pmc=1.16.5" --project-cache-dir .gradle/forge-1.16.5 build
.\gradlew.bat "-Pmc=1.18.2" --project-cache-dir .gradle/forge-1.18.2 build
```

The default is 1.18.2. The distributable JARs appear in `build/forge-<version>/libs/` after `reobfJar` completes.

Set `JAVA_HOME` to JDK 25 for 26.3. Its ForgeGradle 7 project uses a separate wrapper and writes to `ports/26.3/build/libs/`.

```powershell
.\ports\26.3\gradlew.bat -p ports/26.3 build
```

On Linux or macOS use the same JDKs and run the shell wrappers from the root.

```sh
# JDK 17
sh gradlew -Pmc=1.16.5 --project-cache-dir .gradle/forge-1.16.5 build
sh gradlew -Pmc=1.18.2 --project-cache-dir .gradle/forge-1.18.2 build
# Switch JAVA_HOME to JDK 25
sh ports/26.3/gradlew -p ports/26.3 build
```

## Verification

The `build` task includes JUnit tests. Replace `build` in a command above with `test` to run just that suite. Reports are in `reports/tests/test/index.html` under the corresponding build directory.

| Check | What it verifies |
| --- | --- |
| [Scanner tests](../src/test/java/com/nexusnode/blockscanner/ScannerTest.java) | An in-memory world exercises bounds, negative coordinates, cancellation, dimension tracking, autoscan, rule persistence, invalid history and registry reports. |
| [Command tests](../src/test/java/com/nexusnode/blockscanner/CommandTreeTest.java) | Both aliases, the permission predicate, subcommand count and namespaced IDs using the target’s Brigadier library. |
| `runServer -PserverHelp` | Forge starts in help mode and can discover the mod. Look for `{blockscanner}` in the development instance’s `logs/debug.log`. |

For an end-to-end check, use a disposable world with the exact Forge version and any content mods you intend to migrate. Follow the [one-chunk rehearsal](OPERATIONS.md#rehearse-in-one-chunk), then save, quit and reopen the world. Verify facing, inventory contents, unavailable chunks and how skipped block entities are reported. Automated tests use a simulated world, so this last check depends on the modpack.

## Where to change the code

- [Shared scanner](../src/main/java/com/nexusnode/blockscanner/) contains command parsing, scheduling, registry reports and configuration. Keep shared sources compatible with Java 8.
- [Version adapters](../ports/) provide the Forge entry point, events, world access, state transfer and block entity handling. Each target has its own pack metadata.
- [Root build](../build.gradle) selects the 1.16.5 or 1.18.2 adapter. The [26.3 build](../ports/26.3/build.gradle) shares the common sources and tests.
- [Gradle properties](../gradle.properties) supplies the mod version. [Common tasks](../gradle/common.gradle) configure compilation, reproducible archives and tests.

These projects use official Minecraft names. See the [mapping notice](https://github.com/MinecraftForge/MCPConfig/blob/master/Mojang.md) for more information.
