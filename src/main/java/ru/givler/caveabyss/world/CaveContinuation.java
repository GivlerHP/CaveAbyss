package ru.givler.caveabyss.world;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraft.world.gen.MapGenRavine;

/**
 * Continues the upper cave network below Y=0.
 *
 * Vanilla and RTG carvers compute tunnel paths independently of the array height:
 * a tunnel whose centre line dips below Y=1 is simply clipped, and every carved cell
 * under Y=10 is filled with lava. Replaying the very same generator (same class, same
 * seeds) with every tunnel moved 64 blocks up inside the array reproduces identical
 * world-space paths over Y=-64..191. The clipped tails then appear under the old floor,
 * and the lava lids of Y=0..9 are re-dug as air, so the seam vanishes. The same replay
 * works during migration because the upper chunk was produced by the same carver.
 */
public final class CaveContinuation {
    static final int SHIFT = 64;
    private static final Map<World, Factory> FACTORIES = new WeakHashMap<World, Factory>();

    private CaveContinuation() { }

    /** @return true if a known carver replayed the chunk. */
    static boolean carve(World world, Block[] upper, int[] lower, int chunkX, int chunkZ,
                         boolean modifyUpper) {
        Factory factory = factory(world);
        if (factory == null) return false;
        Block[] shifted = new Block[65536];
        int bedrock = Block.getIdFromBlock(Blocks.bedrock);
        for (int column = 0; column < 256; column++) {
            int vanillaColumn = column << 8;
            for (int y = 0; y < SHIFT; y++) {
                int id = lower[DeepWorldGenerator.lowerIndex(column, y)];
                shifted[vanillaColumn | y] = id == 0 ? null
                        : y < 10 || id == bedrock ? Blocks.bedrock : Blocks.stone;
            }
            for (int y = SHIFT; y < 256; y++) {
                Block block = upper[vanillaColumn | (y - SHIFT)];
                // The original pass turned carved cells below Y=10 into lava; restore
                // diggable rock so the replay can open them as air again.
                if (y - SHIFT < 10 && isLava(block)) block = Blocks.stone;
                // The old floor was bedrock and is never dug by carvers.
                if (y - SHIFT <= 4 && block == Blocks.bedrock) block = Blocks.stone;
                shifted[vanillaColumn | y] = block;
            }
        }
        MapGenBase caves = factory.caves(), ravines = factory.ravines();
        if (caves != null) caves.func_151539_a(null, world, chunkX, chunkZ, shifted);
        if (ravines != null) ravines.func_151539_a(null, world, chunkX, chunkZ, shifted);

        for (int column = 0; column < 256; column++) {
            int vanillaColumn = column << 8;
            for (int y = 10; y < SHIFT; y++) {
                if (!isAir(shifted[vanillaColumn | y])) continue;
                int index = DeepWorldGenerator.lowerIndex(column, y);
                if (lower[index] != 0 && lower[index] != bedrock) lower[index] = 0;
            }
            if (!modifyUpper) continue;
            for (int y = 0; y <= 12; y++) {
                if (!isAir(shifted[vanillaColumn | (y + SHIFT)])) continue;
                Block old = upper[vanillaColumn | y];
                if (old == Blocks.stone || old == Blocks.bedrock && y <= 4 || y < 10 && isLava(old))
                    upper[vanillaColumn | y] = Blocks.air;
            }
        }
        return true;
    }

    static boolean isLava(Block block) {
        return block == Blocks.lava || block == Blocks.flowing_lava;
    }

    private static boolean isAir(Block block) {
        return block == null || block == Blocks.air;
    }

    private static synchronized Factory factory(World world) {
        if (FACTORIES.containsKey(world)) return FACTORIES.get(world);
        Factory factory = detect(world);
        FACTORIES.put(world, factory);
        return factory;
    }

    /** Uses the carvers actually installed in the overworld provider (after InitMapGenEvent). */
    private static Factory detect(World world) {
        if (!(world instanceof WorldServer)) return null;
        IChunkProvider provider = ((WorldServer) world).theChunkProviderServer;
        if (provider instanceof ChunkProviderServer)
            provider = ((ChunkProviderServer) provider).currentChunkProvider;
        if (provider == null) return null;
        String caveClass = null, ravineClass = null;
        for (Class<?> type = provider.getClass(); type != null && type != Object.class; type = type.getSuperclass())
            for (Field field : type.getDeclaredFields()) {
                if (!MapGenBase.class.isAssignableFrom(field.getType())) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(provider);
                    if (value instanceof MapGenCaves && caveClass == null) caveClass = value.getClass().getName();
                    else if (value instanceof MapGenRavine && ravineClass == null) ravineClass = value.getClass().getName();
                } catch (Exception ignored) { }
            }
        Factory factory = new Factory(kind(caveClass, MapGenCaves.class), kind(ravineClass, MapGenRavine.class));
        cpw.mods.fml.common.FMLLog.info("[CaveAbyss] Cave continuation: caves=%s ravines=%s", caveClass, ravineClass);
        return factory.cave == Kind.NONE && factory.ravine == Kind.NONE ? null : factory;
    }

    private static Kind kind(String name, Class<?> vanilla) {
        if (name == null) return Kind.NONE;
        if (name.equals(vanilla.getName())) return Kind.VANILLA;
        if (name.equals("rtg.world.gen.MapGenCavesRTG") || name.equals("rtg.world.gen.MapGenRavineRTG"))
            return Kind.RTG;
        // An unknown carver cannot be replayed faithfully; keep the old behaviour.
        return Kind.NONE;
    }

    private enum Kind { NONE, VANILLA, RTG }

    private static final class Factory {
        final Kind cave, ravine;
        Factory(Kind cave, Kind ravine) { this.cave = cave; this.ravine = ravine; }

        MapGenBase caves() {
            switch (cave) {
                case VANILLA: return new ShiftedCaves();
                case RTG: return RtgShiftedCarvers.caves();
                default: return null;
            }
        }

        MapGenBase ravines() {
            switch (ravine) {
                case VANILLA: return new ShiftedRavine();
                case RTG: return RtgShiftedCarvers.ravines();
                default: return null;
            }
        }
    }

    /** Only the outermost tunnel call is shifted; branches inherit the shifted position. */
    static final class ShiftedCaves extends MapGenCaves {
        private boolean shifted;

        @Override
        protected void func_151541_a(long seed, int chunkX, int chunkZ, Block[] blocks, double x, double y,
                                     double z, float width, float yaw, float pitch, int step, int steps,
                                     double vertical) {
            if (shifted) {
                super.func_151541_a(seed, chunkX, chunkZ, blocks, x, y, z, width, yaw, pitch, step, steps, vertical);
                return;
            }
            shifted = true;
            try {
                super.func_151541_a(seed, chunkX, chunkZ, blocks, x, y + SHIFT, z, width, yaw, pitch, step, steps, vertical);
            } finally {
                shifted = false;
            }
        }
    }

    static final class ShiftedRavine extends MapGenRavine {
        @Override
        protected void func_151540_a(long seed, int chunkX, int chunkZ, Block[] blocks, double x, double y,
                                     double z, float width, float yaw, float pitch, int step, int steps,
                                     double vertical) {
            super.func_151540_a(seed, chunkX, chunkZ, blocks, x, y + SHIFT, z, width, yaw, pitch, step, steps, vertical);
        }
    }
}
