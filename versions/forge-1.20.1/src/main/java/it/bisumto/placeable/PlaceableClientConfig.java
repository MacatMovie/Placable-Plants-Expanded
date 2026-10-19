package it.bisumto.placeable;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

/** Launches the same organized settings interface used by all supported versions. */
public final class PlaceableClientConfig {
    private PlaceableClientConfig() {}

    public static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new PlaceableConfigScreen(parent)));
    }
}
