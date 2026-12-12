# Smart Particles for NeoForge 26.4

Requires Minecraft Java Edition 26.4 and Java 25. NeoForge 26.4.0.21-beta or newer within the 26.4 line. Configuration is available through the built-in Mods screen.

The [performance update](../../benchmarks/26.4/README.md) adapts camera checks to particle counts and removes particles in batches. Defaults remain 5,000 particles with Smart Camera Culling enabled. Configuration remains at `.minecraft/config/smart_particles/config.json`.

## Build

Run `.\gradlew.bat clean build` on Windows or `./gradlew clean build` on Linux/macOS with JDK 25. Playable JARs are written to `build/libs/`; do not install the `-sources.jar`.
