package dev.menucamera.api;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import net.minecraft.client.gui.GuiScreen;

import dev.menucamera.CameraPath.Pose;
import dev.menucamera.MenuBackground;
import dev.menucamera.ScreenCameraState;

public final class MenuCameraApi {

    private static final Map<Class<? extends GuiScreen>, Binding> screens = new HashMap<>();
    private static final Map<Class<? extends GuiScreen>, Optional<CameraTransition>> resolved = new HashMap<>();

    private MenuCameraApi() {}

    /**
     * Registers the default route for this screen and its subclasses. The closest binding wins.
     */
    public static Registration register(Class<? extends GuiScreen> type, CameraTransition transition) {
        Objects.requireNonNull(type, "type");
        Binding binding = new Binding(Objects.requireNonNull(transition, "transition"));
        if (screens.putIfAbsent(type, binding) != null) {
            throw new IllegalStateException("Camera already registered for " + type.getName());
        }
        resolved.clear();
        return () -> {
            if (screens.get(type) == binding) {
                screens.remove(type);
                resolved.clear();
            }
        };
    }

    public static Optional<CameraTransition> forScreenType(Class<? extends GuiScreen> type) {
        Objects.requireNonNull(type, "type");
        if (screens.isEmpty()) return Optional.empty();
        return resolved.computeIfAbsent(type, MenuCameraApi::findBinding);
    }

    private static Optional<CameraTransition> findBinding(Class<? extends GuiScreen> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            Binding match = screens.get(current);
            if (match != null) return Optional.of(match.transition);
        }
        return Optional.empty();
    }

    /**
     * Selects a tab route for this screen instance. It also works before the screen is opened.
     */
    public static void selectTab(GuiScreen screen, CameraTransition transition) {
        ((ScreenCameraState) Objects.requireNonNull(screen)).menuCamera$setTab(Objects.requireNonNull(transition));
    }

    /**
     * Returns this instance to its class registration or built-in route.
     */
    public static void clearTab(GuiScreen screen) {
        ((ScreenCameraState) Objects.requireNonNull(screen)).menuCamera$setTab(null);
    }

    /**
     * The effective third-party binding, including the selected tab.
     */
    public static Optional<CameraTransition> forScreen(GuiScreen screen) {
        CameraTransition tab = ((ScreenCameraState) Objects.requireNonNull(screen)).menuCamera$getTab();
        return tab != null ? Optional.of(tab) : forScreenType(screen.getClass());
    }

    /**
     * Most recently drawn camera pose, including sway, while the current screen displays the scene.
     */
    public static Optional<Pose> currentPose() {
        return MenuBackground.currentPose();
    }

    public interface Registration extends AutoCloseable {

        @Override
        void close();
    }

    private static final class Binding {

        final CameraTransition transition;

        Binding(CameraTransition transition) {
            this.transition = transition;
        }
    }
}
