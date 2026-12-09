# Menu Camera

Menu Camera is a client-side Fabric mod for Minecraft Java 1.20.1 and Java 17. Put the release JAR in the instance's `mods` directory. The test build runs with Fabric Loader 0.20.1 alone.

The opening camera pulls away from the last Mojang loading frame and flies through the cave. The 50-degree view, four-second spline, page destinations, time-driven sway and 69-frame title follow LabyMod 51.1. The title starts one second into the flight. The world list, server list and options use a half-second camera move. Connecting and returning from a disconnect use three seconds. Minecraft supplies the interactive buttons, lists and loading progress.

The renderer bakes blocks, lava surfaces and colored lighting into a static mesh when the block atlas becomes available. Cave creatures and minecarts use the original geometry and a 7.48-second animation. Animated bones transform static vertex buffers each frame. The menu uses the configured frame limit and the game's vertical sync setting. Title and entity textures load directly from the mod JAR.

## Build

The test environment uses Gradle 9.8.2 on JDK 25, a Java 17 toolchain, Python 3 and Pillow. Supply the production 51.1 `common.jar` from commit `0a822694`.

```powershell
python -m pip install Pillow
python tools/import_scene.py .local/upstream/official-51.1/common.jar
.\gradlew.bat test build
```

The import script checks the archive digest and extracts the schematic, animated entity rig, animation and texture. It repacks the 69 title frames into nine sheets. The release JAR is written under `build/libs`. Runtime assets under `src/main/resources/assets/menu_camera` are included in the repository. Reference files, local testing tools, game instances and screenshots are ignored by Git. Asset redistribution terms have yet to be verified separately from the code license.

The comparison video shows LabyMod 4.0.0. The independent renderer uses its own lighting and does not reproduce the full upstream post-processing pipeline. GUI scale and window dimensions affect the apparent size of the title and vanilla controls.
