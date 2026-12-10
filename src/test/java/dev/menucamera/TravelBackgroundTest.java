package dev.menucamera;

import org.junit.Assert;
import org.junit.Test;

import javax.imageio.ImageIO;

public class TravelBackgroundTest {
    @Test
    public void includesTheWidescreenWaitingBackdrop() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/menu_camera/textures/scene/waiting.png")) {
            Assert.assertNotNull(stream);
            var image = ImageIO.read(stream);
            Assert.assertEquals(1920, image.getWidth());
            Assert.assertEquals(1080, image.getHeight());
        }
    }
}
