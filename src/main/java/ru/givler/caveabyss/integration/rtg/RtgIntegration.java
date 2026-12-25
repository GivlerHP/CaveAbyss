package ru.givler.caveabyss.integration.rtg;

import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.Loader;
import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import ru.givler.caveabyss.world.DeepStructureHooks;
import ru.givler.caveabyss.world.DeepWorldGenerator;

public final class RtgIntegration {
    private RtgIntegration() {}

    public static void postInit() {
        if (!Loader.isModLoaded("RTG")) return;
        try {
            Class.forName("rtg.integration.ChunkExtension", false, RtgIntegration.class.getClassLoader());
        } catch (ClassNotFoundException absent) {
            FMLLog.warning("[CaveAbyss] RTG lacks ChunkExtension. Install Ariamis RTG for deep terrain and mineshafts.");
            return;
        }
        // Keep every direct RTG reference behind a separate class loading boundary.
        Generator.install();
        FMLLog.info("[CaveAbyss] Registered RTG deep terrain and mineshafts");
    }

    static final class Generator extends rtg.integration.ChunkExtension {
        static void install() {
            register(new Generator());
        }

        @Override
        public int[] prepareTerrain(World world, Block[] blocks, int x, int z) {
            return DeepWorldGenerator.prepareTerrain(world, blocks, x, z);
        }

        @Override
        public void attachTerrain(Chunk chunk, int[] terrain) {
            DeepWorldGenerator.onProvideChunk(chunk, terrain);
        }

        @Override
        public void prepareMineshafts(IChunkProvider provider, World world, int x, int z) {
            DeepStructureHooks.prepareMineshafts(provider, world, x, z);
        }

        @Override
        public void populateMineshafts(IChunkProvider provider, World world, int x, int z) {
            DeepStructureHooks.populateMineshafts(provider, world, x, z);
        }
    }
}
