package it.bisumto.placeable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Older Minecraft input adapter for the shared draggable list scrollbar. */
abstract class PlaceableScrollbarScreen extends Screen {
    protected PlaceableScrollbarScreen(Component title) { super(title); }
    protected abstract boolean scrollbarPressed(double x, double y);
    protected abstract boolean scrollbarDragged(double x, double y);
    protected abstract boolean scrollbarReleased();

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && scrollbarPressed(x, y)) return true;
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && scrollbarDragged(x, y)) return true;
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && scrollbarReleased()) return true;
        return super.mouseReleased(x, y, button);
    }
}
