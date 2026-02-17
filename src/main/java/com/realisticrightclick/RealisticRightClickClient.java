package com.realisticrightclick;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class RealisticRightClickClient implements ClientModInitializer {
    private static final KeyBinding.Category REALISTIC_RIGHT_CLICK_CATEGORY =
            KeyBinding.Category.create(Identifier.ofVanilla("realisticrightclick"));

    public static final KeyBinding OFFHAND_MODIFIER_KEY = KeyBindingHelper.registerKeyBinding(
            new KeyBinding(
                    "key.realisticrightclick.use_offhand_modifier",
                    InputUtil.Type.KEYSYM,
                    GLFW.GLFW_KEY_LEFT_ALT,
                    REALISTIC_RIGHT_CLICK_CATEGORY
            )
    );

    @Override
    public void onInitializeClient() {
        // No-op: keybinding registration occurs during static initialization.
    }
}
