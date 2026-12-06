package ru.givler.caveabyss.client;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.client.registry.RenderingRegistry;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;
import ru.givler.caveabyss.block.BlockDripleaf;
import ru.givler.caveabyss.block.BlockGlowLichen;
import ru.givler.caveabyss.block.BlockSporeBlossom;

/** Models without a 1.7.10 equivalent: spore blossom, glow lichen faces and dripleaves. */
public final class ModernPlantRenderer implements ISimpleBlockRenderingHandler {
    private final int renderId;

    private ModernPlantRenderer(int renderId) { this.renderId = renderId; }

    public static void register() {
        int id = RenderingRegistry.getNextAvailableRenderId();
        BlockSporeBlossom.setRenderId(id);
        BlockGlowLichen.setRenderId(id);
        BlockDripleaf.setRenderId(id);
        RenderingRegistry.registerBlockHandler(new ModernPlantRenderer(id));
    }

    @Override
    public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
                                    RenderBlocks renderer) {
        Tessellator tess = Tessellator.instance;
        tess.setBrightness(block.getMixedBrightnessForBlock(world, x, y, z));
        tess.setColorOpaque_F(1, 1, 1);
        if (renderer.hasOverrideBlockTexture()) {
            renderer.drawCrossedSquares(renderer.overrideBlockTexture, x, y, z, 1F);
            return true;
        }
        if (block instanceof BlockSporeBlossom) {
            BlockSporeBlossom blossom = (BlockSporeBlossom) block;
            // Vanilla model: a flat base under the ceiling and four petals that hang from
            // the centre towards the sides; the petal sprite has its stem at the bottom edge.
            horizontal(tess, blossom.baseIcon(), x, y + 15.9 / 16, z, 0, 0, 0, false);
            horizontal(tess, blossom.baseIcon(), x, y + 15.9 / 16, z, 0, 0, 0, true);
            petals(tess, blossom.getIcon(0, 0), x, y, z);
        } else if (block instanceof BlockGlowLichen) {
            IIcon icon = block.getIcon(0, 0);
            double e = 0.01;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (!BlockGlowLichen.faceSolid(world, x, y, z, side)) continue;
                switch (side) {
                    case DOWN: horizontal(tess, icon, x, y + e, z, 0, 0, 0, false); horizontal(tess, icon, x, y + e, z, 0, 0, 0, true); break;
                    case UP: horizontal(tess, icon, x, y + 1 - e, z, 0, 0, 0, true); horizontal(tess, icon, x, y + 1 - e, z, 0, 0, 0, false); break;
                    case NORTH: wallZ(tess, icon, x, y, z + e); break;
                    case SOUTH: wallZ(tess, icon, x, y, z + 1 - e); break;
                    case WEST: wallX(tess, icon, x + e, y, z); break;
                    default: wallX(tess, icon, x + 1 - e, y, z);
                }
            }
        } else if (block instanceof BlockDripleaf) {
            BlockDripleaf leaf = (BlockDripleaf) block;
            int metadata = world.getBlockMetadata(x, y, z);
            if (leaf.isBig()) {
                if (leaf.isLeaf(world, x, y, z)) {
                    cross(tess, leaf.stemIcon(false), x, y, z, 11 / 16D);
                    int tilt = BlockDripleaf.tilt(metadata);
                    double drop = tilt == BlockDripleaf.PARTIAL ? 0.25 : tilt == BlockDripleaf.FULL ? 0.6 : 0;
                    int facing = BlockDripleaf.facing(metadata);
                    // Facing 0..3 = south, west, north, east; the far edge droops.
                    double s = facing == 0 ? drop : 0, w = facing == 1 ? drop : 0,
                            n = facing == 2 ? drop : 0, ea = facing == 3 ? drop : 0;
                    leafQuad(tess, leaf.leafIcon(), x, y + 15 / 16D, z, n, s, w, ea);
                } else {
                    cross(tess, leaf.stemIcon(false), x, y, z, 1);
                }
            } else {
                boolean upper = (metadata & 8) != 0;
                cross(tess, leaf.stemIcon(upper), x, y, z, upper ? 0.8 : 1);
                if (upper) {
                    horizontal(tess, leaf.leafIcon(), x, y + 13 / 16D, z, 0, 0, 0, true);
                    horizontal(tess, leaf.leafIcon(), x, y + 13 / 16D, z, 0, 0, 0, false);
                }
            }
        }
        return true;
    }

    private static void cross(Tessellator tess, IIcon icon, double x, double y, double z, double height) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU();
        double vTop = icon.getInterpolatedV(16 - 16 * height), vBottom = icon.getMaxV();
        double a = 0.05, b = 0.95, top = y + height;
        double[][] lines = {{a, a, b, b}, {b, b, a, a}, {a, b, b, a}, {b, a, a, b}};
        for (double[] l : lines) {
            tess.addVertexWithUV(x + l[0], top, z + l[1], u0, vTop);
            tess.addVertexWithUV(x + l[0], y, z + l[1], u0, vBottom);
            tess.addVertexWithUV(x + l[2], y, z + l[3], u1, vBottom);
            tess.addVertexWithUV(x + l[2], top, z + l[3], u1, vTop);
        }
    }

    /** Four petals hinged at the centre just under the ceiling, drooping outwards. */
    private static void petals(Tessellator tess, IIcon icon, double x, double y, double z) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        double cx = x + .5, cz = z + .5, top = y + 15.5 / 16, rim = y + 9.5 / 16;
        double reach = 7.5 / 16, side = 4 / 16D;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            double ox = d[0] * reach, oz = d[1] * reach;     // outward
            double px = -d[1] * side, pz = d[0] * side;      // across the petal
            // Stem (texture bottom, v1) at the centre, tip (v0) at the outer rim.
            tess.addVertexWithUV(cx - px, top, cz - pz, u0, v1);
            tess.addVertexWithUV(cx + px, top, cz + pz, u1, v1);
            tess.addVertexWithUV(cx + ox + px, rim, cz + oz + pz, u1, v0);
            tess.addVertexWithUV(cx + ox - px, rim, cz + oz - pz, u0, v0);
            tess.addVertexWithUV(cx + ox - px, rim, cz + oz - pz, u0, v0);
            tess.addVertexWithUV(cx + ox + px, rim, cz + oz + pz, u1, v0);
            tess.addVertexWithUV(cx + px, top, cz + pz, u1, v1);
            tess.addVertexWithUV(cx - px, top, cz - pz, u0, v1);
        }
    }

    /** Flat square at height y; {@code up} picks the visible side. */
    private static void horizontal(Tessellator tess, IIcon icon, double x, double y, double z,
                                   double a, double b, double c, boolean up) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        if (up) {
            tess.addVertexWithUV(x, y, z, u0, v0);
            tess.addVertexWithUV(x, y, z + 1, u0, v1);
            tess.addVertexWithUV(x + 1, y, z + 1, u1, v1);
            tess.addVertexWithUV(x + 1, y, z, u1, v0);
        } else {
            tess.addVertexWithUV(x, y, z, u0, v0);
            tess.addVertexWithUV(x + 1, y, z, u1, v0);
            tess.addVertexWithUV(x + 1, y, z + 1, u1, v1);
            tess.addVertexWithUV(x, y, z + 1, u0, v1);
        }
    }

    /** Leaf whose corners may sink: n/s/w/e lower the matching edge. */
    private static void leafQuad(Tessellator tess, IIcon icon, double x, double y, double z,
                                 double n, double s, double w, double e) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        double nw = y - n - w, ne = y - n - e, sw = y - s - w, se = y - s - e;
        tess.addVertexWithUV(x, nw, z, u0, v0);
        tess.addVertexWithUV(x, sw, z + 1, u0, v1);
        tess.addVertexWithUV(x + 1, se, z + 1, u1, v1);
        tess.addVertexWithUV(x + 1, ne, z, u1, v0);
        tess.addVertexWithUV(x + 1, ne, z, u1, v0);
        tess.addVertexWithUV(x + 1, se, z + 1, u1, v1);
        tess.addVertexWithUV(x, sw, z + 1, u0, v1);
        tess.addVertexWithUV(x, nw, z, u0, v0);
    }

    private static void wallZ(Tessellator tess, IIcon icon, double x, double y, double z) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        tess.addVertexWithUV(x, y + 1, z, u0, v0); tess.addVertexWithUV(x, y, z, u0, v1);
        tess.addVertexWithUV(x + 1, y, z, u1, v1); tess.addVertexWithUV(x + 1, y + 1, z, u1, v0);
        tess.addVertexWithUV(x + 1, y + 1, z, u1, v0); tess.addVertexWithUV(x + 1, y, z, u1, v1);
        tess.addVertexWithUV(x, y, z, u0, v1); tess.addVertexWithUV(x, y + 1, z, u0, v0);
    }

    private static void wallX(Tessellator tess, IIcon icon, double x, double y, double z) {
        double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
        tess.addVertexWithUV(x, y + 1, z, u0, v0); tess.addVertexWithUV(x, y, z, u0, v1);
        tess.addVertexWithUV(x, y, z + 1, u1, v1); tess.addVertexWithUV(x, y + 1, z + 1, u1, v0);
        tess.addVertexWithUV(x, y + 1, z + 1, u1, v0); tess.addVertexWithUV(x, y, z + 1, u1, v1);
        tess.addVertexWithUV(x, y, z, u0, v1); tess.addVertexWithUV(x, y + 1, z, u0, v0);
    }

    @Override
    public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
        GL11.glPushMatrix();
        GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.setBrightness(0xF000F0);
        tess.setColorOpaque_F(1, 1, 1);
        cross(tess, block.getIcon(0, metadata), 0, 0, 0, 1);
        tess.draw();
        GL11.glPopMatrix();
    }

    @Override public boolean shouldRender3DInInventory(int modelId) { return false; }
    @Override public int getRenderId() { return renderId; }
}
