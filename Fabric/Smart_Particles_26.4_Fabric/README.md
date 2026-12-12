# Smart Particles for Fabric 26.4

Requires Minecraft Java Edition 26.4 and Java 25. Fabric Loader 0.20.1 or newer. Mod Menu 22.0.0-rc.1 is optional for the configuration button. Fabric API 0.169.3+26.4 is used on the development classpath for Mod Menu interface injection; Smart Particles does not require it directly.

The [performance update](../../benchmarks/26.4/README.md) adapts camera checks to particle counts and removes particles in batches. Defaults remain 5,000 particles with Smart Camera Culling enabled. Configuration remains at `.minecraft/config/smart_particles/config.json`.

## Build

Run `.\gradlew.bat clean build` on Windows or `./gradlew clean build` on Linux/macOS with JDK 25. Playable JARs are written to `build/libs/`; do not install the `-sources.jar`.
