package servers.endcraft.auth.client.mixins;

import com.mojang.authlib.minecraft.MinecraftSessionService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface mixin {
    @Mutable
    @Accessor("user")
    void setUser(User user);

    @Accessor("minecraftSessionService")
    MinecraftSessionService getMinecraftSessionService();

    @Mutable
    @Accessor("minecraftSessionService")
    void setMinecraftSessionService(MinecraftSessionService service);
}
