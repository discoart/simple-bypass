package servers.endcraft.skin;

import java.net.URI;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {
        "com.mojang.authlib.yggdrasil.TextureUrlChecker",
        "net.minecraft.client.renderer.texture.SkinTextureDownloader"
})
public abstract class mixin {
    @Inject(method = "isAllowedTextureDomain", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void allowEndcraftTextures(String url, CallbackInfoReturnable<Boolean> info) {
        try {
            URI uri = URI.create(url).normalize();
            String path = uri.getPath();
            if ("https".equalsIgnoreCase(uri.getScheme()) && "endcraft.ru".equalsIgnoreCase(uri.getHost())
                    && uri.getUserInfo() == null && (uri.getPort() == -1 || uri.getPort() == 443)
                    && path != null && (path.startsWith("/skins/") || path.startsWith("/cloaks/"))) {
                info.setReturnValue(true);
            }
        } catch (IllegalArgumentException ignored) { }
    }

    @ModifyVariable(method = "processLegacySkin", at = @At("HEAD"), argsOnly = true, ordinal = 0,
            require = 0)
    private static NativeImage resizeHdSkin(NativeImage original) {
        int width = original.getWidth();
        int height = original.getHeight();
        if (width <= 64 || width % 64 != 0 || (height != width && height * 2 != width)) return original;
        int scale = width / 64;
        int targetHeight = height / scale;
        NativeImage resized = new NativeImage(64, targetHeight, false);
        try {
            for (int y = 0; y < targetHeight; y++) {
                for (int x = 0; x < 64; x++) {
                    resized.setPixel(x, y, original.getPixel(x * scale, y * scale));
                }
            }
        } catch (RuntimeException | Error e) {
            resized.close();
            throw e;
        } finally {
            original.close();
        }
        return resized;
    }
}
