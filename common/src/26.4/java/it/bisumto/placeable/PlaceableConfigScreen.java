package it.bisumto.placeable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Unified lightweight configuration UI. Only saved entries are indexed; no registry enumeration. */
public final class PlaceableConfigScreen extends Screen {
    private static final String[] NAMES = {
            "Placement Blacklist", "Worldgen Surface Blacklist", "Plant Placement Blacklist",
            "Plant Worldgen Blacklist", "Additional Placeable Plants", "Additional Block Placements", "Expanded Worldgen Placement"
    };
    private static final String[] DESCRIPTIONS = {
            "Surfaces that disallow expanded plant placement, both manually and during world generation.",
            "Surfaces excluded from expanded plant placement during world generation only.",
            "Plants that keep their vanilla placement rules when placed by a player.",
            "Plants that keep their vanilla placement rules during world generation.",
            "Additional block IDs or #tags that should use the expanded placement rules. Useful for modded plants.",
            AdditionalBlockPlacements.SYNTAX + " " + AdditionalBlockPlacements.PRIORITY
                    + " These supports apply outside world generation.",
            "Enable expanded plant placement during world generation. Disabling this does not affect manual placement."
    };
    private static final int WORLDGEN_TOGGLE = 6;
    private static final int ROW_HEIGHT = 31;
    private static final int TOP = 49;
    private final Screen parent;
    private int firstRow;
    private int rowCount;
    private int left;
    private int panelWidth;

    public PlaceableConfigScreen(Screen parent) {
        super(Component.literal("Placable Plants: Expanded"));
        this.parent = parent;
    }

    @Override protected void init() { rebuild(); }

    private void rebuild() {
        clearWidgets();
        panelWidth = Math.min(Math.max(250, width - 32), 680);
        left = (width - panelWidth) / 2;
        int controlX = left + panelWidth / 2 + 5;
        int controlWidth = Math.max(90, panelWidth / 2 - 12);
        rowCount = Math.max(1, Math.min(NAMES.length, (height - TOP - 43) / ROW_HEIGHT));
        firstRow = Math.max(0, Math.min(firstRow, NAMES.length - rowCount));
        for (int i = firstRow; i < Math.min(NAMES.length, firstRow + rowCount); i++) {
            final int index = i;
            int y = TOP + (i - firstRow) * ROW_HEIGHT;
            String value = i == WORLDGEN_TOGGLE ? (PlaceableUiValues.worldgenEnabled() ? "ON" : "OFF") :
                    "Edit... (" + PlaceableUiValues.read(i).size() + ")";
            addRenderableWidget(Button.builder(Component.literal(value), button -> {
                if (index == WORLDGEN_TOGGLE) {
                    try {
                        PlaceableUiValues.setWorldgenEnabled(!PlaceableUiValues.worldgenEnabled());
                        rebuild();
                    } catch (RuntimeException exception) {
                        button.setMessage(Component.literal("Save failed"));
                        button.setTooltip(Tooltip.create(Component.literal("Could not save config: " + exception.getMessage())));
                    }
                } else {
                    PlaceableScreenNavigation.open(minecraft, new EntryScreen(this, index));
                }
            }).tooltip(Tooltip.create(Component.literal(DESCRIPTIONS[i])))
                    .bounds(controlX, y + 2, controlWidth, 20).build());
        }
        if (rowCount < NAMES.length) {
            addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
                firstRow = Math.max(0, firstRow - 1); rebuild();
            }).bounds(left, height - 54, 36, 20).build());
            addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
                firstRow = Math.min(NAMES.length - rowCount, firstRow + 1); rebuild();
            }).bounds(left + 42, height - 54, 36, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 75, height - 28, 150, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, 16, 0xFFFFFFFF);
        for (int i = firstRow; i < Math.min(NAMES.length, firstRow + rowCount); i++) {
            int y = TOP + (i - firstRow) * ROW_HEIGHT + 8;
            String label = NAMES[i];
            g.text(font, Component.literal(shortLabel(label, Math.max(15, (panelWidth / 2 - 20) / 6))),
                    left + 8, y, 0xFFE8E8E8, false);
        }
    }

    private static String shortLabel(String s, int max) {
        return s.length() > max ? s.substring(0, Math.max(1, max - 3)) + "..." : s;
    }

    @Override public void onClose() { PlaceableScreenNavigation.open(minecraft, parent); }

    /** Staged list editor with search, single-entry editing and a draggable scroll track. */
    private static final class EntryScreen extends PlaceableScrollbarScreen {
        private final PlaceableConfigScreen parent;
        private final int index;
        private final List<String> entries;
        private final List<String> filtered = new ArrayList<>();
        private EditBox search;
        private EditBox custom;
        private Button[] rowButtons = new Button[0];
        private int offset;
        private int count;
        private int left;
        private int panelWidth;
        private boolean draggingBar;
        private double dragGrab;
        private String message = "";

        EntryScreen(PlaceableConfigScreen parent, int index) {
            super(Component.literal(NAMES[index]));
            this.parent = parent;
            this.index = index;
            this.entries = PlaceableUiValues.read(index);
        }

        @Override protected void init() {
            clearWidgets();
            panelWidth = Math.min(width - 24, 490);
            left = (width - panelWidth) / 2;
            count = Math.max(1, (height - 168) / 23);
            search = addRenderableWidget(new EditBox(font, left, 51, panelWidth, 20,
                    Component.literal("Search entries")));
            search.setMaxLength(160);
            search.setHint(Component.literal("Filter this list..."));
            search.setResponder(v -> { offset = 0; updateFilter(); refresh(); });
            rowButtons = new Button[count];
            for (int row = 0; row < count; row++) {
                final int rowNum = row;
                rowButtons[row] = addRenderableWidget(Button.builder(Component.literal("Remove"), b -> removeRow(rowNum))
                        .bounds(left + panelWidth - 96, 78 + row * 23, 78, 20).build());
            }
            int actionY = height - 79;
            boolean supportList = index == PlaceableUiValues.ADDITIONAL_BLOCK_PLACEMENTS;
            custom = addRenderableWidget(new EditBox(font, left, actionY, panelWidth - 72, 20,
                    Component.literal("Block ID or #tag")));
            custom.setMaxLength(240);
            custom.setHint(Component.literal(supportList ? AdditionalBlockPlacements.EXAMPLE : "modid:block or #modid:tag"));
            if (supportList) {
                custom.setTooltip(Tooltip.create(Component.literal(DESCRIPTIONS[index])));
            }
            addRenderableWidget(Button.builder(Component.literal("Add"), b -> addCustom())
                    .bounds(left + panelWidth - 67, actionY, 67, 20).build());
            addRenderableWidget(Button.builder(Component.literal("▲"), b -> scroll(-3))
                    .bounds(left, height - 53, 36, 20).build());
            addRenderableWidget(Button.builder(Component.literal("▼"), b -> scroll(3))
                    .bounds(left + 41, height - 53, 36, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                    .bounds(left + panelWidth - 210, height - 29, 102, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Save"), b -> save())
                    .bounds(left + panelWidth - 103, height - 29, 103, 20).build());
            updateFilter();
            refresh();
        }

        // Small searches only scan entries in this particular config list.
        private void updateFilter() {
            filtered.clear();
            String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
            for (String id : entries) {
                if (id.toLowerCase(Locale.ROOT).contains(query)) filtered.add(id);
            }
        }

        private int maxOffset() { return Math.max(0, filtered.size() - count); }
        private int trackX() { return left + panelWidth - 12; }
        private int trackTop() { return 78; }
        private int trackHeight() { return Math.max(23, count * 23 - 3); }
        private int thumbHeight() {
            if (filtered.size() <= count) return trackHeight();
            return Math.min(trackHeight(), Math.max(15,
                    (int) Math.round(trackHeight() * (double) count / filtered.size())));
        }
        private int thumbTravel() { return Math.max(0, trackHeight() - thumbHeight()); }
        private int thumbTop() {
            return trackTop() + (maxOffset() == 0 ? 0 :
                    (int) Math.round((double) offset / maxOffset() * thumbTravel()));
        }

        private void refresh() {
            offset = Math.max(0, Math.min(offset, maxOffset()));
            for (int i = 0; i < rowButtons.length; i++) {
                Button b = rowButtons[i];
                boolean hasEntry = offset + i < filtered.size();
                b.setVisible(hasEntry);
                b.active = hasEntry;
                if (hasEntry) b.setMessage(Component.literal("× Remove"));
            }
        }

        private void scroll(int delta) {
            offset = Math.max(0, Math.min(maxOffset(), offset + delta));
            refresh();
        }

        private void removeRow(int row) {
            int i = offset + row;
            if (i >= filtered.size()) return;
            String id = filtered.get(i);
            entries.remove(id);
            message = "Removed " + id + " (Save to apply)";
            updateFilter();
            refresh();
        }

        private void addCustom() {
            String raw = custom.getValue().trim().toLowerCase(Locale.ROOT);
            if (!PlaceableConfig.isValidConfigEntry(raw)) {
                message = "Invalid ID. Use modid:block or #modid:tag";
                return;
            }
            if (entries.contains(raw)) {
                message = "That entry is already in this list";
                return;
            }
            // Absent optional mods are valid here: no registry scan or installed-block requirement.
            entries.add(raw);
            custom.setValue("");
            message = "Added " + raw + " (Save to apply)";
            updateFilter();
            refresh();
        }

        private void save() {
            try {
                PlaceableUiValues.write(index, entries);
                PlaceableScreenNavigation.open(minecraft, parent);
            } catch (Exception exception) {
                message = "Could not save config: " + exception.getMessage();
            }
        }

        @Override protected boolean scrollbarPressed(double mx, double my) {
            if (maxOffset() <= 0 || mx < trackX() - 3 || mx > trackX() + 13 ||
                    my < trackTop() || my >= trackTop() + trackHeight()) return false;
            int thumb = thumbTop();
            // Clicking the handle preserves the grab point; clicking the track jumps to that position.
            dragGrab = (my >= thumb && my < thumb + thumbHeight()) ?
                    my - thumb : thumbHeight() / 2.0;
            draggingBar = true;
            moveThumb(my);
            return true;
        }

        @Override protected boolean scrollbarDragged(double mx, double my) {
            if (!draggingBar) return false;
            moveThumb(my);
            return true;
        }

        @Override protected boolean scrollbarReleased() {
            if (!draggingBar) return false;
            draggingBar = false;
            return true;
        }

        private void moveThumb(double my) {
            if (thumbTravel() == 0 || maxOffset() == 0) return;
            double pos = Math.max(0, Math.min(thumbTravel(), my - dragGrab - trackTop()));
            offset = (int) Math.round(pos / thumbTravel() * maxOffset());
            refresh();
        }

        public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
            return scrollWheel(mouseX, mouseY, amount);
        }
        public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
            return scrollWheel(mouseX, mouseY, vertical);
        }
        private boolean scrollWheel(double x, double y, double amount) {
            if (x >= left && x < left + panelWidth && y >= trackTop() &&
                    y < trackTop() + trackHeight() && amount != 0) {
                scroll(amount < 0 ? 3 : -3);
                return true;
            }
            return false;
        }

        @Override public void extractRenderState(GuiGraphicsExtractor g) {
            
            super.extractRenderState(g);
            g.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
            g.centeredText(font, Component.literal("Manage individual block IDs and #tags"), width / 2, 29, 0xFFAAAAAA);
            if (filtered.isEmpty()) {
                g.centeredText(font, Component.literal("No matching entries"), width / 2, 98, 0xFFAAAAAA);
            }
            for (int i = 0; i < rowButtons.length; i++) {
                int row = offset + i;
                if (row >= filtered.size()) break;
                int y = 78 + i * 23;
                g.fill(left, y, left + panelWidth - 103, y + 20, 0x66303030);
                g.text(font, Component.literal(shortLabel(filtered.get(row), Math.max(12, (panelWidth - 114) / 6))),
                        left + 6, y + 6, 0xFFE0E0E0, false);
            }
            // Scrollbar remains visible even for short lists, and the thumb is draggable if it overflows.
            int sx = trackX();
            g.fill(sx, trackTop(), sx + 9, trackTop() + trackHeight(), 0x99202020);
            int sy = thumbTop();
            int mx = g.mouseX();
            int my = g.mouseY();
            int thumbColor = draggingBar || (mx >= sx - 2 && mx < sx + 11 &&
                    my >= sy && my < sy + thumbHeight()) ? 0xFFE0E0E0 : 0xFFAAAAAA;
            g.fill(sx + 1, sy, sx + 8, sy + thumbHeight(), thumbColor);
            String status = filtered.size() + " shown / " + entries.size() + " total";
            g.text(font, Component.literal(status), left + 84, height - 46, 0xFFB0B0B0, false);
            if (!message.isEmpty()) {
                g.text(font, Component.literal(shortLabel(message, Math.max(16, panelWidth / 6))), left,
                        height - 91, 0xFFFFD080, false);
            }
        }

        @Override public void onClose() { PlaceableScreenNavigation.open(minecraft, parent); }
    }
}
