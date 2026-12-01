package it.bisumto.placeable;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional client entrypoint; only Mod Menu instantiates this class. */
public final class PlaceableModMenu implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return PlaceableConfigScreen::new;
    }
}
