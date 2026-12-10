# Menu Camera

Menu Camera adds a four-second cave fly-through to the Minecraft 1.7.10 Forge client. Install the release JAR in the instance's `mods` directory alongside GTNHLib 0.12.9 or later and UniMixins. The server can run without Menu Camera.

The opening captures the displayed loading screen. At the main menu the camera settles into a slow sway. Opening Options, Singleplayer or Multiplayer moves the camera over half a second. World and server entry use a three-second route. Forge retains control of world-loading text and progress.

With CustomMainMenu installed, the root menu keeps its own buttons and actions over the moving cave. Open **Mods > Menu Camera > Config** to toggle the background override. It defaults to enabled. Other client mods can register screen and tab destinations through `MenuCameraApi` and supply a `CameraTransition.Motion` for custom interpolation.

## Build

Run the Gradle wrapper with JDK 25. The branch includes the baked terrain, animated entity rig and title textures under `src/main/resources/assets/menu_camera`.

```powershell
.\gradlew.bat test build
```

The release JAR is in `build/libs`. To regenerate the baked meshes from the 1.20.1 checkout, run `python tools/bake_cave.py PATH_TO_CHECKOUT` with Pillow and NumPy installed. Asset redistribution terms require separate verification from the code license.
