# Menu Camera

Menu Camera is a client-side Fabric mod for Minecraft Java 1.20.1 and Java 17. Put the release JAR in the instance's `mods` directory. The build targets Fabric Loader 0.16.10 and its bundled MixinExtras 0.4.1.

The opening camera pulls away from the rendered loading frame and flies through the cave. The 50-degree view, four-second spline, page destinations, time-driven sway and 69-frame title follow LabyMod 51.1. The title starts one second into the flight. The title UI scales down around the screen center and fades in with the camera's remaining distance, including its rotation. Mouse hit testing follows the transformed controls, and early opening input is delayed. The world list, server list and options use a half-second camera move. Connecting and returning from a disconnect use three seconds. Minecraft supplies the interactive buttons, lists and loading progress.

Startup capture wraps the game's overlay rendering call after the initial resource reload completes. It captures the actual framebuffer for vanilla and replacement overlays, including render methods cancelled by other mixins. Overlay completion callbacks continue during the camera transition. Overlays with longer completion animations stay behind the finished title until they remove themselves. This integration uses the standard GameRenderer overlay path.

The renderer bakes blocks, lava surfaces and colored lighting into a static mesh when the block atlas becomes available. Cave creatures and minecarts use the original geometry and a 7.48-second animation. Animated bones transform static vertex buffers each frame. The menu uses the configured frame limit and the game's vertical sync setting. Title and entity textures load directly from the mod JAR.

When the camera flies past the cave exit during a world or server join, the theme's night landscape fills the view behind the cave. Minecraft draws the current loading status and spawn-region progress over it. Incoming terrain takes over as the player's chunk becomes available.

## 第三方模组接入

从 0.5.0 开始，客户端模组可以为整个界面或界面内的标签指定镜头。使用 Fabric Loom 时，把发布 JAR 放入开发项目的 `libs/`，在 `dependencies` 中加入 `modImplementation files('libs/MenuCamera-fabric-1.20.1-0.5.1.jar')`。在第三方模组的 `fabric.mod.json` 的 `depends` 中加入 `"menu_camera": ">=0.5.0"`。下面使用 Mojang 映射，Loom 会根据项目映射转换发布 JAR。

```java
import dev.menucamera.CameraPath.Pose;
import dev.menucamera.CameraPath.View;
import dev.menucamera.api.CameraTransition;
import dev.menucamera.api.MenuCameraApi;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.Screen;

public final class GalleryClient implements ClientModInitializer {
    // GalleryScreen 是你的模组提供的界面类。
    private static final CameraTransition DETAILS =
            new CameraTransition(new Pose(23, 13, 15, -38, -13, 0), 700);

    @Override
    public void onInitializeClient() {
        MenuCameraApi.register(GalleryScreen.class, View.OPTIONS.transition());
    }

    // 在详情标签的点击回调中调用。
    public static void showDetails(Screen screen) {
        MenuCameraApi.selectTab(screen, DETAILS);
    }

    // 在默认标签的点击回调中调用。
    public static void showOverview(Screen screen) {
        MenuCameraApi.clearTab(screen);
    }
}
```

`Pose(x, y, z, yaw, pitch, roll)` 使用洞穴场景坐标，角度单位为度。仅传目标位置时，`new CameraTransition(pose)` 使用与设置页相同的 500 毫秒缓动。快速切换会从当前镜头位置接续，默认沿较短方向旋转。时长为零时立即到位。所有镜头共享场景原有的轻微摆动。

需要手调运动轨迹时，第三个参数接受 `CameraTransition.Motion`。以下例子使用线性时间计算一段抬升弧线，框架负责起点、终点和中途切换。

```java
CameraTransition flyUp = new CameraTransition(
        new Pose(28, 14, 18, -32, -10, 0), 900,
        (from, to, t) -> {
            double eased = t * t * (3 - 2 * t);
            Pose base = from.toward(to, eased);
            return new Pose(base.x(), base.y() + 2 * Math.sin(Math.PI * t), base.z(),
                    base.yaw(), base.pitch(), base.roll());
        });
```

- `selectTab(screen, route)` 优先于类注册，只作用于传入的界面实例。重复选择同一路线会继续当前动画。可在打开界面前预选标签。
- `register` 支持子类匹配，最具体的类优先。同一类重复注册会抛出异常。返回的 `Registration.close()` 可解除注册。
- `forScreen(screen)` 查询该实例的第三方绑定，`forScreenType(type)` 查询类绑定。`currentPose()` 返回当前界面最近一次绘制的可见镜头位置，便于调试取点。
- 在客户端线程调用这些方法。适用范围是菜单场景，启动飞行动画期间主界面暂用内置路线。第三方界面可调用原版 `renderBackground`，自绘全屏不透明背景会遮住洞穴。运动回调会在渲染期间采样，应保持轻量并返回有限坐标。

## Build

The test environment uses Gradle 9.8.2 on JDK 25, a Java 17 toolchain, Python 3 and Pillow. To reimport assets, place the production 51.1 `common.jar` and `fancy-theme.jar` from commit `0a822694` in the same directory.

```powershell
python -m pip install Pillow
python tools/import_scene.py .local/upstream/official-51.1/common.jar
.\gradlew.bat test build
```

The import script checks the archive digest and extracts the schematic, animated entity rig, animation and texture. It repacks the 69 title frames into nine sheets. The release JAR is written under `build/libs`. Runtime assets under `src/main/resources/assets/menu_camera` are included in the repository. Reference files, local testing tools, game instances and screenshots are ignored by Git. Asset redistribution terms have yet to be verified separately from the code license.

The comparison video shows LabyMod 4.0.0. The independent renderer uses its own lighting and does not reproduce the full upstream post-processing pipeline. GUI scale and window dimensions affect the apparent size of the title and vanilla controls.
