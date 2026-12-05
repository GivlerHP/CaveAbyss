package ru.givler.caveabyss.world;

import net.minecraft.block.Block;
import net.minecraft.world.gen.MapGenBase;
import rtg.world.gen.MapGenCavesRTG;
import rtg.world.gen.MapGenRavineRTG;

/** Loaded only after CaveContinuation found RTG carvers in the overworld provider. */
final class RtgShiftedCarvers {
    private RtgShiftedCarvers() { }

    static MapGenBase caves() { return new Caves(); }
    static MapGenBase ravines() { return new Ravines(); }

    private static final class Caves extends MapGenCavesRTG {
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
                super.func_151541_a(seed, chunkX, chunkZ, blocks, x, y + CaveContinuation.SHIFT, z,
                        width, yaw, pitch, step, steps, vertical);
            } finally {
                shifted = false;
            }
        }
    }

    private static final class Ravines extends MapGenRavineRTG {
        @Override
        protected void func_151540_a(long seed, int chunkX, int chunkZ, Block[] blocks, double x, double y,
                                     double z, float width, float yaw, float pitch, int step, int steps,
                                     double vertical) {
            super.func_151540_a(seed, chunkX, chunkZ, blocks, x, y + CaveContinuation.SHIFT, z,
                    width, yaw, pitch, step, steps, vertical);
        }
    }
}
