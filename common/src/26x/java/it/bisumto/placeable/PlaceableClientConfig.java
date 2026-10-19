package it.bisumto.placeable;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Opens the settings directly instead of NeoForge's redundant single-section selector. */
public final class PlaceableClientConfig {
    private PlaceableClientConfig() {}

    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (minecraft, parent) -> new PlaceableConfigScreen(parent));
    }
}
