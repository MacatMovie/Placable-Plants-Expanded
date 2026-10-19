package it.bisumto.placeable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Minimal Minecraft-version-specific screen-navigation adapter.
 *  26.1 uses Minecraft#setScreen, while 26.2+ moved it to Minecraft#gui.
 */
final class PlaceableScreenNavigation {
    private PlaceableScreenNavigation() {}

    static void open(Minecraft client, Screen screen) {
        client.gui.setScreen(screen);
    }
}
