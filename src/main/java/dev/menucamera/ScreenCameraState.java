package dev.menucamera;

import dev.menucamera.api.CameraTransition;

/**
 * Instance storage supplied by the Screen mixin.
 */
public interface ScreenCameraState {

    CameraTransition menuCamera$getTab();

    void menuCamera$setTab(CameraTransition transition);
}
