# SCP-97 (Java Edition)

A port of the Bedrock add-on "SCP-97 Thiên Thần" 1.0.27 for Fabric, Forge and NeoForge, Minecraft 1.21.11 to 26.4.1.

## Building

Needs JDK 25. One source tree builds all 24 targets; `//? if >=26.4 {` comments are [Stonecutter](https://stonecutter.kikugie.dev) switches.

    ./gradlew :26.4.1-fabric:build      # one target
    ./gradlew build                     # everything

Jars go to `build/libs`. The first Forge build of each Minecraft version decompiles the game and takes about ten minutes.

## Releasing

GitHub Actions builds every push to `main`. To publish a release, set `mod_version` in `gradle.properties`, commit, then push a matching tag. Push the tag by itself: when it went up together with `main`, GitHub did not start the release build.

    git push origin main
    git tag v1.0.2
    git push origin v1.0.2

## Testing

`tools/selftest.sh 26.4.1-fabric` starts a client, creates a flat world, plays through the mod's behaviour, and saves screenshots.
With `SCP97_BENCH=1` it takes close-ups and measures the frame rate with ten SCP-97s instead.

## Assets

`tools/convert_assets.py` regenerates `src/main/resources/assets/scp97` from the add-on's resource pack. It also writes the lighter meshes (`scp97_far*`) used at a distance. The mod icon, `src/main/resources/scp97.png`, is the add-on's own.

## License

The code is licensed under the [GNU General Public License v3.0](LICENSE). The models, textures, sounds, animations and icon come from the add-on and belong to its author, so that license does not cover them.
