# Minecraft 26.4 port

## Performance update

Fabric 1.17.1 and NeoForge 26.4.1 passed compilation, client startup and settings screen checks. The [benchmark report](../benchmarks/26.4/README.md) covers CPU timings, randomized priority checks and culling intervals. The gameplay tests below apply to the original port.

### Updated JAR checksums (SHA-256)

```text
c193278f525b74eee6b8e81e8abc0126f3e840e114e2d45c0b1cc37c4b6f85f5  smart_particles+mc26.4-1.17.1.jar
39e7752edfa2a13d4dc33d019c9fbba124b7a626ba728f99e78c166f90b7ff75  smart_particles-26.4.1.jar
```

## Original port

Both projects target Minecraft 26.4 and Java 25.

| Component | Fabric | NeoForge |
| --- | --- | --- |
| Smart Particles | 1.17.0 | 26.4.0 |
| Loader | 0.20.1 | 26.4.0.21-beta |
| Configuration | Optional Mod Menu 22.0.0-rc.1 | Built-in Mods screen |
| Build | Loom 1.20.1, Gradle 9.9.4 | ModDevGradle 2.0.147, Gradle 9.2.1 |

Fabric API 0.169.3+26.4 is present in the Fabric development client. The particle engine now uses Reference2IntOpenHashMap for tracked counts. The settings screen now receives just the graphics extractor when rendering. Source comparisons with 26.3 confirmed that these adaptations and the startup log version are the only Java changes.

On December 11, 2026, both builds passed compilation and packaging. Isolated development clients loaded the particle and renderer mixin targets, opened the settings screen, verified the 5,000 limit and enabled culling, and exited successfully. The release JARs were checked for Minecraft version constraints and absence of the temporary startup check.

The maintainer then tested gameplay in the Fabric and NeoForge development clients with the startup check removed and confirmed that both passed.

## Release JAR checksums (SHA-256)

```text
192b178f9869cbf6c610bd86c33c7f7e92280cec0060ec9e1807306900f740a0  smart_particles+mc26.4-1.17.0.jar
7eae62c89570e28f99fbed0313b778432ac9d269438bd0fd1e79694b0d2f4142  smart_particles-26.4.0.jar
```
