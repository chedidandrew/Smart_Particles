# Smart Particles 26.4 CPU benchmark

December 11, 2026. Baseline commit 838812e (Fabric 1.17.0 and NeoForge 26.4.0) versus local Fabric 1.17.1 and NeoForge 26.4.1. All four target Minecraft 26.4.

From the Smart_Particles directory, put JDK 25 on PATH and run the following three times. Use separate scratch directories for each loader.

```
python benchmarks/26.4/run.py ./benchmark-output/Fabric Fabric
python benchmarks/26.4/run.py ./benchmark-output/NeoForge NeoForge
```

The harness compiles both tick methods with stand-ins for Minecraft objects and three Java ArrayDeque queues. Each timed invocation starts with a replenished synthetic scene. Queue preparation and checks are outside the timer. The camera faces forward with a 70-degree FOV. The cap is 5,000. Ten percent of particles have a tracked limit. Each JVM alternates execution order, warms up for 10 batches and reports the median of 11 batch means. Each batch has max(16, floor(160000 / particle count)) ticks.

The six raw files list particle count, percentage behind the camera, culling enabled (1 or 0), baseline and candidate microseconds per tick, and percentage time saved. The table reports the median of three JVM results per loader. Both loaders share the same algorithm. Variation between columns includes timing noise.

| Particles | Behind | Culling | Fabric µs before → after | NeoForge µs before → after |
| ---: | ---: | --- | ---: | ---: |
| 200 | 0% | On | 0.650 → 0.099 | 0.636 → 0.098 |
| 800 | 0% | On | 1.607 → 0.368 | 1.517 → 0.331 |
| 2,000 | 0% | On | 3.760 → 1.979 | 3.721 → 1.924 |
| 5,000 | 0% | On | 9.063 → 9.841 | 9.019 → 9.394 |
| 5,000 | 50% | On | 83.397 → 37.666 | 88.616 → 36.013 |
| 5,100 | 0% | On | 134.765 → 62.571 | 132.303 → 62.723 |
| 10,000 | 0% | On | 727.000 → 379.038 | 779.906 → 410.569 |
| 16,000 | 50% | On | 1005.725 → 473.294 | 1033.275 → 482.481 |
| 5,100 | 50% | Off | 146.706 → 64.000 | 135.971 → 54.242 |

The new code checks the hard cap every tick. Below or at the cap, camera checks run every 10 ticks through 250 particles, 5 through 1,000, 2 through 2,500 and every tick above that. Offscreen particles can linger up to nine extra ticks and may reappear if the camera turns. Equal scores favor earlier entries. The benchmark excludes extra simulation work from retained particles, rendering, GPU time and FPS. The small slowdown at 5,000 fully visible particles was under one microsecond per tick in these medians.

The harness checks 1,200 seeded cases against a sorted reference plus cadence boundaries and immediate cap changes. Separate Minecraft development clients verified mixin loading and the default settings screen. In-world performance remains unmeasured.
