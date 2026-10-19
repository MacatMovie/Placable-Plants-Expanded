package it.bisumto.placeable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Minecraft 26.2+ event adapter for the shared draggable list scrollbar. */
abstract class PlaceableScrollbarScreen extends Screen {
    protected PlaceableScrollbarScreen(Component title) { super(title); }
    protected abstract boolean scrollbarPressed(double x, double y);
    protected abstract boolean scrollbarDragged(double x, double y);
    protected abstract boolean scrollbarReleased();

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && scrollbarPressed(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == 0 && scrollbarDragged(event.x(), event.y())) return true;
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && scrollbarReleased()) return true;
        return super.mouseReleased(event);
    }
}
