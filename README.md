# SCP-97 (Java Edition)

A port of the Bedrock add-on "SCP-97 Thiên Thần" 1.0.27 for Fabric, Forge and NeoForge, Minecraft 1.21.11 to 26.4.1.

## Building

Needs JDK 25. One source tree builds all 24 targets; `//? if >=26.4 {` comments are [Stonecutter](https://stonecutter.kikugie.dev) switches.

    ./gradlew :26.4.1-fabric:build      # one target
    ./gradlew build                     # everything

Jars go to `build/libs`. The first Forge build of each Minecraft version decompiles the game and takes about ten minutes.

## Testing

`tools/selftest.sh 26.4.1-fabric` starts a client, creates a flat world, plays through the mod's behaviour, and saves screenshots.
With `SCP97_BENCH=1` it takes close-ups and measures the frame rate with ten SCP-97s instead.

## Assets

`tools/convert_assets.py` regenerates `src/main/resources/assets/scp97` from the add-on's resource pack. It also writes the lighter meshes (`scp97_far*`) used at a distance. The assets belong to the add-on's author.
