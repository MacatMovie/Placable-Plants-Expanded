package it.bisumto.placeable;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Small config backend; immutable snapshots keep worldgen reads lock-free. */
final class FabricConfigStore {
    private static final Logger LOGGER = LogManager.getLogger("placeable");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String[] KEYS = {"placement_blacklist", "worldgen_blacklist", "plant_placement_blacklist",
            "plant_worldgen_blacklist", "additional_placeable_plants", "additional_block_placements"};
    static final int ADDITIONAL_BLOCK_PLACEMENTS_INDEX = 5;
    private static final String WORLDGEN_KEY = "disable_expanded_worldgen_placement";
    private static final Snapshot DEFAULTS = new Snapshot(List.of(List.of(), List.of("#minecraft:leaves"),
            List.of(), List.of("minecraft:lily_pad"), List.of(), List.of()), false);
    private record Snapshot(List<List<String>> lists, boolean disableWorldgen) {}
    private static volatile Snapshot current = DEFAULTS;
    private static Path file;
    private static boolean writable = true;
    private static Predicate<String> validator = s -> true;

    static synchronized void load(Predicate<String> validEntry) {
        validator = validEntry;
        current = DEFAULTS;
        writable = true;
        file = FabricLoader.getInstance().getConfigDir().resolve("placeable-common.json");
        if (Files.notExists(file)) {
            try { persist(DEFAULTS); }
            catch (RuntimeException error) { LOGGER.error("Could not create {}. Using defaults.", file, error); }
            return;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject placement = root.has("placement") ? root.getAsJsonObject("placement") : new JsonObject();
            List<List<String>> lists = new ArrayList<>();
            for (int i = 0; i < KEYS.length; i++) {
                if (!placement.has(KEYS[i])) { lists.add(DEFAULTS.lists().get(i)); continue; }
                boolean supportList = i == ADDITIONAL_BLOCK_PLACEMENTS_INDEX;
                JsonElement list = placement.get(KEYS[i]);
                if (supportList && !list.isJsonArray()) {
                    lists.add(List.of());
                    continue;
                }
                JsonArray arr = list.getAsJsonArray();
                List<String> entries = new ArrayList<>();
                for (JsonElement item : arr) {
                    if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                            || (!supportList && !validEntry.test(item.getAsString().trim()))) {
                        if (!supportList) {
                            LOGGER.warn("Ignoring invalid Placeable Plants entry in {}: {}", KEYS[i], item);
                        }
                        continue;
                    }
                    entries.add(item.getAsString().trim());
                }
                lists.add(List.copyOf(entries));
            }
            boolean disabled = false;
            if (placement.has(WORLDGEN_KEY)) {
                JsonElement value = placement.get(WORLDGEN_KEY);
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                    throw new IllegalArgumentException(WORLDGEN_KEY + " must be true or false");
                }
                disabled = value.getAsBoolean();
            }
            current = new Snapshot(List.copyOf(lists), disabled);
        } catch (IOException | RuntimeException error) {
            // Do not destroy malformed or unreadable user configuration.
            writable = false;
            LOGGER.error("Cannot read {}. Using defaults; writes disabled until restart after correcting the file.", file, error);
        }
    }

    static final class ListValue {
        private final int index;
        ListValue(int index) { this.index = index; }
        public List<? extends String> get() { return current.lists().get(index); }
        public void set(List<? extends String> entries) { setList(index, entries); }
    }
    static final class BooleanValue {
        public boolean get() { return current.disableWorldgen(); }
        public void set(boolean value) { setDisabled(value); }
    }
    private static synchronized void setList(int index, List<? extends String> entries) {
        List<String> clean = new ArrayList<>();
        for (String entry : entries) {
            if (entry != null && (index == ADDITIONAL_BLOCK_PLACEMENTS_INDEX || validator.test(entry.trim()))) {
                clean.add(entry.trim());
            }
        }
        List<List<String>> lists = new ArrayList<>(current.lists());
        lists.set(index, List.copyOf(clean));
        commit(new Snapshot(List.copyOf(lists), current.disableWorldgen()));
    }
    private static synchronized void setDisabled(boolean value) {
        commit(new Snapshot(current.lists(), value));
    }
    private static void commit(Snapshot next) {
        persist(next);
        current = next;
    }
    private static void persist(Snapshot snapshot) {
        if (file == null) throw new IllegalStateException("Config has not been loaded");
        if (!writable) throw new IllegalStateException("Correct the malformed config file and restart first");
        Path temp = null;
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            JsonObject placement = new JsonObject();
            for (int i = 0; i < KEYS.length; i++) placement.add(KEYS[i], GSON.toJsonTree(snapshot.lists().get(i)));
            placement.addProperty(WORLDGEN_KEY, snapshot.disableWorldgen());
            root.add("placement", placement);
            temp = Files.createTempFile(file.getParent(), "placeable-", ".tmp");
            Files.writeString(temp, GSON.toJson(root) + System.lineSeparator(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException error) {
            LOGGER.error("Could not save Placeable Plants configuration to {}", file, error);
            throw new IllegalStateException("Could not write " + file.getFileName(), error);
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }
}
