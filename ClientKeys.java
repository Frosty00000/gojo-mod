package dev.gptmobile.gojospatial;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=GojoSpatial.ID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class ClientKeys {
    private static final int[] CODES = {GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V,
        GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_B};
    private static final String[] NAMES = {"blue", "red", "purple", "infinity", "domain", "heal", "teleport", "flash"};
    static final KeyMapping[] KEYS = new KeyMapping[8];
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e) {
        for (int i=0; i<8; i++) {
            KEYS[i] = new KeyMapping("key.gojospatial."+NAMES[i], InputConstants.Type.KEYSYM,
                CODES[i], "key.categories.gojospatial");
            e.register(KEYS[i]);
        }
    }
    @EventBusSubscriber(modid=GojoSpatial.ID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.GAME)
    public static final class Ticks {
        @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
            Minecraft mc=Minecraft.getInstance();
            for (int i=0; i<8; i++) {
                if (KEYS[i] == null) continue;
                while (KEYS[i].consumeClick()) {
                    if (mc.player != null && mc.screen == null && !mc.isPaused())
                        PacketDistributor.sendToServer(new GojoSpatial.Cast(i));
                }
            }
        }
    }
}
