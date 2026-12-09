package dev.menucamera;

import org.junit.Assert;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;

public class MixinCompatibilityTest {
    @Test
    public void redirectTargetsUseLoader01610AnnotationFormat() throws IOException {
        int redirects = 0;
        for (String name : new String[]{"TitleScreenMixin", "ListMixin"}) {
            var mixin = new ClassNode();
            try (var input = getClass().getResourceAsStream("/dev/menucamera/mixin/" + name + ".class")) {
                Assert.assertNotNull(input);
                new ClassReader(input).accept(mixin, ClassReader.SKIP_CODE);
            }
            for (var method : mixin.methods) {
                if (method.visibleAnnotations == null) continue;
                for (var annotation : method.visibleAnnotations) {
                    if (!annotation.desc.equals("Lorg/spongepowered/asm/mixin/injection/Redirect;")) continue;
                    redirects++;
                    int index = annotation.values.indexOf("at");
                    Assert.assertTrue(name + "." + method.name + " must declare an injection target", index >= 0);
                    Assert.assertTrue(name + "." + method.name + " must use a single @At for MixinExtras 0.4.1",
                            annotation.values.get(index + 1) instanceof AnnotationNode);
                }
            }
        }
        Assert.assertEquals(5, redirects);
    }
}
