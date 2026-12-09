package dev.menucamera.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.menucamera.MenuBackground;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/ReloadableResourceManager;createReload(Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;Ljava/util/concurrent/CompletableFuture;Ljava/util/List;)Lnet/minecraft/server/packs/resources/ReloadInstance;"))
    private ReloadInstance menuCamera$observeInitialReload(ReloadableResourceManager resources, Executor background,
                                                           Executor gameThread, CompletableFuture<?> initialTask,
                                                           List<PackResources> packs, Operation<ReloadInstance> original) {
        ReloadInstance reload = original.call(resources, background, gameThread, initialTask, packs);
        MenuBackground.observeInitialReload(reload.done());
        return reload;
    }

    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void useConfiguredMenuFramerate(CallbackInfoReturnable<Integer> callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (MenuBackground.usesScene(minecraft)) {
            callback.setReturnValue(minecraft.getWindow().getFramerateLimit());
        }
    }
}
