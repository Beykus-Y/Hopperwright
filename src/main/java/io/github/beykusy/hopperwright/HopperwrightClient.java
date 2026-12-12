package io.github.beykusy.hopperwright;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;

public final class HopperwrightClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        MenuScreens.register((WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
            Hopperwright.STONECUTTER_MENU, StonecutterControlScreen::new);
    }
}
