/*
 * You can join to lobby without brand spoofing, but inserver modes will reject your join, so spoofing is necessary
 */

package servers.endcraft.mixin.spoofer;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.NoRenderParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.ClientBrandRetriever", remap = false, priority = 2000)
public abstract class mixin {
    @Inject(method = "getClientModName", at = @At("HEAD"), cancellable = true, remap = false)
    private static void spoofBrand(CallbackInfoReturnable<String> info) {
        info.setReturnValue("neoforge");
    }
}

/*
 * In the mode "pillars", server using mod-specific particle from server modpack, we should skip it
 */

@Mixin(ParticleEngine.class)
abstract class skipPartMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "createParticle", at = @At("RETURN"), cancellable = true)
    private void skipPart(CallbackInfoReturnable<Particle> info) {
        if (info.getReturnValue() == null && level != null) {
            info.setReturnValue(new servers.endcraft.mixin.spoofer.skipPart(level));
        }
    }
}

final class skipPart extends NoRenderParticle {
    skipPart(ClientLevel level) {
        super(level, 0.0, 0.0, 0.0);
    }
}
