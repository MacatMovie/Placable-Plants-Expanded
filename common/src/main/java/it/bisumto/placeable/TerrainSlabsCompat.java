package it.bisumto.placeable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Optional bridge to Countered's Terrain Slabs. No loader or Terrain Slabs compile dependency. */
public final class TerrainSlabsCompat {
    private static final Logger LOGGER = LogManager.getLogger("placeable");
    private static final String PREFIX = "net.countered.terrainslabs.";

    private TerrainSlabsCompat() {}

    // Lazy initialization: only after a slab is encountered during a placement check,
    // when the block registries and Terrain Slabs' explicit mapping are available.
    private static class Holder {
        static final Bridge BRIDGE = Bridge.load();
    }

    public static BlockState baseState(BlockState floor) {
        if (!(floor.getBlock() instanceof SlabBlock) || !floor.hasProperty(SlabBlock.TYPE)) {
            return null;
        }
        Bridge bridge = Holder.BRIDGE;
        if (bridge == null) return null;
        Block base = bridge.baseBlock(floor.getBlock());
        return base == null ? null : base.defaultBlockState();
    }

    /** Do not grant expanded placement when Terrain Slabs cannot correctly seat the plant. */
    public static boolean allowsPlacement(BlockState plant, BlockState floor, BlockGetter world, BlockPos floorPos) {
        Bridge bridge = Holder.BRIDGE;
        if (bridge == null) return false;
        if (floor.hasProperty(SlabBlock.WATERLOGGED) && floor.getValue(SlabBlock.WATERLOGGED)) {
            return false;
        }
        try {
            if (!(boolean) bridge.vegetationEnabled.invokeExact()) return false;
            if (floor.getValue(SlabBlock.TYPE) != SlabType.BOTTOM) return true;
            if (bridge.legacyOffset != null) {
                // 1.20.1 v4: Terrain Slabs owns offset block states, placement and worldgen conversion.
                return (boolean) bridge.legacyOffset.invokeExact(world, floorPos.above(), plant);
            }
            // v3: use the same candidate check as the slab rendering/shape system.
            return (boolean) bridge.candidate.invokeExact(plant);
        } catch (Throwable error) {
            rethrowFatal(error);
            bridge.warnOnce(error);
            return false;
        }
    }

    private static void rethrowFatal(Throwable error) {
        if (error instanceof VirtualMachineError fatal) throw fatal;
        if (error instanceof ThreadDeath fatal) throw fatal;
    }

    private static final class Bridge {
        final Map<Block, Block> reverse;
        final Class<?> originInterface;
        final MethodHandle origin;
        final MethodHandle vegetationEnabled;
        final MethodHandle legacyOffset;
        final MethodHandle candidate;
        private final java.util.concurrent.atomic.AtomicBoolean warned = new java.util.concurrent.atomic.AtomicBoolean();

        Bridge(Map<Block, Block> reverse, Class<?> originInterface, MethodHandle origin,
               MethodHandle vegetationEnabled, MethodHandle legacyOffset, MethodHandle candidate) {
            this.reverse = reverse;
            this.originInterface = originInterface;
            this.origin = origin;
            this.vegetationEnabled = vegetationEnabled;
            this.legacyOffset = legacyOffset;
            this.candidate = candidate;
        }

        static Bridge load() {
            Class<?> mapClass;
            try {
                mapClass = Class.forName(PREFIX + "block.ModSlabsMap", false, TerrainSlabsCompat.class.getClassLoader());
            } catch (ClassNotFoundException absent) {
                return null;
            } catch (LinkageError incompatible) {
                LOGGER.warn("Terrain Slabs mapping unavailable; expanded slab support disabled", incompatible);
                return null;
            }
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                MethodType bool = MethodType.methodType(boolean.class);
                Class<?> config;
                try {
                    config = Class.forName(PREFIX + "config.TSConfig"); // 26.3 v3.5
                } catch (ClassNotFoundException older) {
                    config = Class.forName(PREFIX + "platform.PlatformConfigHooks");
                }
                MethodHandle enabled = lookup.findStatic(config, "isVegetationOnSlabsEnabled", bool);
                Class<?> originInterface = null;
                try {
                    originInterface = Class.forName(PREFIX + "block.interfaces.ISlabCopy");
                } catch (ClassNotFoundException notV4) {
                    // v3 uses a central full-block -> slab map instead.
                }
                if (originInterface != null) {
                    MethodHandle origin = lookup.findVirtual(originInterface, "getOriginBlock", MethodType.methodType(Block.class))
                            .asType(MethodType.methodType(Block.class, Block.class));
                    Class<?> offset = Class.forName(PREFIX + "block.interfaces.IOffsetState");
                    MethodHandle canOffset = lookup.findStatic(offset, "canGenerateOntop",
                            MethodType.methodType(boolean.class, BlockGetter.class, BlockPos.class, BlockState.class));
                    LOGGER.info("Terrain Slabs compatibility enabled (v4 offset states)");
                    return new Bridge(Map.of(), originInterface, origin, enabled, canOffset, null);
                }
                // All supplied v3 releases expose the same explicit map field. Copy once;
                // deliberately do not use the 26.3 automatic matching cache or guess slab names.
                Field field = mapClass.getDeclaredField("SLAB_MAP");
                if (!field.trySetAccessible()) throw new IllegalAccessException("Terrain Slabs SLAB_MAP is not accessible");
                Map<?, ?> forward = (Map<?, ?>) field.get(null);
                Map<Block, Block> reverse = new IdentityHashMap<>();
                for (Map.Entry<?, ?> entry : forward.entrySet()) {
                    if (entry.getKey() instanceof Block base && entry.getValue() instanceof SlabBlock slab && base != slab) {
                        reverse.put(slab, base);
                    }
                }
                Class<?> helper;
                try {
                    helper = Class.forName(PREFIX + "util.OnTopHelper");
                } catch (ClassNotFoundException older) {
                    helper = Class.forName(PREFIX + "util.MixinHelper"); // 1.21.1 v3.1
                }
                MethodHandle candidate = lookup.findStatic(helper, "terrain_slabs$isStateValidOnTop",
                        MethodType.methodType(boolean.class, BlockState.class));
                LOGGER.info("Terrain Slabs compatibility enabled (v3, {} explicit slab mappings)", reverse.size());
                return new Bridge(reverse, null, null, enabled, null, candidate);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                LOGGER.warn("Terrain Slabs compatibility unavailable; keeping existing placement behavior", error);
                return null;
            }
        }

        Block baseBlock(Block slab) {
            if (origin == null) return reverse.get(slab);
            if (!originInterface.isInstance(slab)) return null;
            try {
                Block base = (Block) origin.invokeExact(slab);
                return base == slab ? null : base;
            } catch (Throwable error) {
                rethrowFatal(error);
                warnOnce(error);
                return null;
            }
        }

        void warnOnce(Throwable error) {
            if (warned.compareAndSet(false, true)) {
                LOGGER.warn("Terrain Slabs compatibility check failed; declining expanded slab placement", error);
            }
        }
    }
}
