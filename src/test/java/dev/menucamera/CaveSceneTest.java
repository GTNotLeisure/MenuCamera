package dev.menucamera;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

public class CaveSceneTest {

    @Test
    public void menuLavaTexturesContainOneCompleteFrame() throws Exception {
        for (String name : new String[] { "lava_still", "lava_flow" }) {
            try (var input = getClass().getResourceAsStream("/assets/menu_camera/textures/scene/" + name + ".png")) {
                var image = javax.imageio.ImageIO.read(input);
                org.junit.jupiter.api.Assertions.assertEquals(image.getWidth(), image.getHeight(), name);
            }
        }
    }

    @Test
    public void loadingOverlayDoesNotClaimReadinessBeforeGpuPreparation() {
        assertFalse(CaveScene.isReady());
    }
}
