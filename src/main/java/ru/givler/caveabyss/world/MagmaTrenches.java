package ru.givler.caveabyss.world;

import java.util.Random;
import java.util.LinkedHashMap;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.WorldChunkManager;
import ru.givler.caveabyss.block.CaveBlocks;
import ru.givler.caveabyss.config.DeepOreConfig;
import ru.givler.caveabyss.integration.mf2.Mf2Integration;
import ru.givler.caveabyss.integration.mbo.OceanContent;

/** Independent of the narrow cave entrances: a flooded fault with intermittent hot vents. */
public final class MagmaTrenches {
    private MagmaTrenches() {}

    // One long candidate per 32 x 32 chunks. Even its outer collar stays inside the region.
    static final class Axis {
        final int x, z, length, width, bed, style, radius;
        final double cos, sin, phase;

        Axis(long seed, int cx, int cz) {
            this(seed, cx, cz, 0);
        }

        Axis(long seed, int cx, int cz, int turn) {
            this(seed, cx, cz, turn, 0, 0);
        }

        Axis(long seed, int cx, int cz, int turn, int ox, int oz) {
            int rx = Math.floorDiv(cx, 32), rz = Math.floorDiv(cz, 32);
            Random r = new Random(seed ^ 0x658AC1D39L ^ rx * OceanGeneration.X ^ rz * OceanGeneration.Z);
            x = rx * 512 + 232 + r.nextInt(49) + ox;
            z = rz * 512 + 232 + r.nextInt(49) + oz;
            style = style(seed, rx, rz);
            int span = r.nextInt(33), spread = r.nextInt(7), base = r.nextInt(4);
            length = (style == 2 ? 148 : style == 4 ? 204 : 176) + span;
            width = (style == 2 ? 19 : style == 4 ? 50 : style == 5 ? 28 : 36) + spread;
            bed = (style == 2 ? 4 : style == 4 ? 13 : style == 5 ? 6 : 8) + base;
            radius = 54 + span;
            double angle = r.nextDouble() * Math.PI + turn * Math.PI / 8;
            cos = Math.cos(angle);
            sin = Math.sin(angle);
            phase = r.nextDouble() * Math.PI * 2;
        }

        double bend(double along) {
            if (style == 5) return 17 * Math.sin(.033 * along + phase) + 4 * Math.sin(.072 * along);
            if (style == 2) return 4 * Math.sin(.045 * along + phase);
            return 9 * Math.sin(.027 * along + phase) + 2 * Math.sin(.061 * along);
        }

        // Project the widest possible collar, including the bend, onto each
        // coordinate. The rest of the region is available along the axis.
        private int room(int coord, double direction, double normal) {
            if (Math.abs(direction) < 1e-8) return length;
            int margin = 2 + (int)Math.ceil((width + (style == 5 ? 21 : 11) + 5) * Math.abs(normal));
            int space = direction > 0 ? 511 - (coord & 511) : coord & 511;
            return (int)((space - margin) / Math.abs(direction));
        }

        // Stop at the first coast instead of leaving short detached pits on the far side.
        // Probe only the biome provider; distant chunks need not be generated.
        int reach(WorldChunkManager manager, int sign) {
            int limit = Math.min(length, Math.min(room(x, sign * cos, sin), room(z, sign * sin, cos)));
            int previous = 0;
            for (int d = 0; ; d = Math.min(limit, d + 16)) {
                int along = sign * d;
                double center = bend(along);
                for (int offset = -12; offset <= 12; offset += 12) {
                    int wx = x + (int)Math.round(along * cos - (center + offset) * sin);
                    int wz = z + (int)Math.round(along * sin + (center + offset) * cos);
                    if (!OceanFloor.deepOcean(manager.getBiomeGenAt(wx, wz))) return previous;
                }
                if (d == limit) return d;
                previous = d;
            }
        }
    }

    // The same regional decision drives both chamber displacement and the surface cut.
    static final class Plan {
        final Axis axis;
        final int start, end;
        final Impact impact;

        boolean crater() { return impact != null; }

        Plan(Axis axis, int start, int end) {
            this.axis = axis;
            this.start = start;
            this.end = end;
            impact = start==0 && end==0 ? new Impact(axis) : null;
        }

        double rim(double remaining) {
            double t = 1 - 2 * Math.max(0, remaining) / (start + end);
            return axis.width * (1 - t * t);
        }

        // Inverse sampling: the chamber formerly on the axis is now beside the
        // rock collar. Blend back into undisturbed cave noise over 72 blocks.
        double displacement(int x, int z) {
            if (crater()) return 0;
            double dx = x - axis.x, dz = z - axis.z;
            double along = dx * axis.cos + dz * axis.sin;
            double remaining = Math.min(start + along, end - along);
            if (remaining <= 0) return 0;
            double across = dz * axis.cos - dx * axis.sin - axis.bend(along);
            double wall = rim(remaining) + 5;
            double distance = Math.abs(across);
            double shift = Math.min(wall, distance) * (1 - smooth((distance - wall) / 72));
            // Fade the displaced caves back to the neighbouring region's noise.
            int edge = Math.min(Math.min(x & 511, 511 - (x & 511)), Math.min(z & 511, 511 - (z & 511)));
            return Math.copySign(shift * smooth(remaining / 36) * smooth(edge / 32.0), across);
        }
    }

    private static int style(long seed, int rx, int rz) {
        return (int)Math.floorMod(seed ^ rx * OceanGeneration.X ^ rz * OceanGeneration.Z, 6L);
    }

    // Require open water beyond the entire rim so a shoreline cannot slice the bowl.
    private static boolean fitsCrater(WorldChunkManager manager, Axis a) {
        if (a.style != 0 || !OceanFloor.deepOcean(manager.getBiomeGenAt(a.x,a.z))) return false;
        int reach = a.radius + 40;
        for (int x = -128; x <= 128; x += 16) for (int z = -128; z <= 128; z += 16)
            if ((x!=0 || z!=0) && x*x + z*z <= reach*reach && !OceanFloor.deepOcean(manager.getBiomeGenAt(a.x+x,a.z+z)))
                return false;
        return true;
    }

    /** Nearest predicted impact, without loading chunks or routing fallback faults. */
    public static int[] locateCrater(WorldChunkManager manager, long seed, int x, int z, int rings) {
        int rx = x >> 9, rz = z >> 9;
        Axis best = null;
        long nearest = Long.MAX_VALUE;
        for (int ring = 0; ring <= rings; ring++) {
            for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j++) {
                if (Math.max(Math.abs(i), Math.abs(j)) != ring || style(seed, rx+i, rz+j) != 0) continue;
                Axis a = new Axis(seed, (rx+i)*32, (rz+j)*32);
                long dx = a.x-x, dz = a.z-z;
                long distance = dx*dx + dz*dz;
                if (distance < nearest && fitsCrater(manager, a)) {
                    best = a;
                    nearest = distance;
                }
            }
            // Even the nearest edge of the next ring is at least ring*512 away.
            if (nearest <= 512L*512*ring*ring) break;
        }
        if (best == null) return null;
        return new int[]{best.x, new Impact(best).height(0, .5)+1, best.z, best.radius};
    }

    static Plan choose(WorldChunkManager manager, long seed, int cx, int cz) {
        Axis origin = new Axis(seed, cx, cz);
        if (fitsCrater(manager, origin)) return new Plan(origin, 0, 0);
        Plan best = null;
        // Search outward from the seeded centre. Fully open oceans keep
        // their first axis and need no extra biome queries.
        for (int radius = 0; radius <= 128; radius += 64) {
            for (int ox = -radius; ox <= radius; ox += 64) {
                for (int oz = -radius; oz <= radius; oz += 64) {
                    if (Math.max(Math.abs(ox), Math.abs(oz)) != radius) continue;
                    best = tryCenter(manager, seed, cx, cz, ox, oz, best);
                    if (best != null && best.start + best.end == 2 * origin.length) return best;
                }
            }
        }
        if (best == null) return null;
        // Refine only around the strongest route, keeping the search bounded.
        int dx = best.axis.x - origin.x, dz = best.axis.z - origin.z;
        for (int ox = -32; ox <= 32; ox += 32) {
            for (int oz = -32; oz <= 32; oz += 32) {
                if (ox == 0 && oz == 0) continue;
                best = tryCenter(manager, seed, cx, cz, dx + ox, dz + oz, best);
                if (best.start + best.end == 2 * origin.length) return best;
            }
        }
        return best;
    }

    private static Plan tryCenter(WorldChunkManager manager, long seed, int cx, int cz,
            int ox, int oz, Plan best) {
        Axis first = new Axis(seed, cx, cz, 0, ox, oz);
        if (!OceanFloor.deepOcean(manager.getBiomeGenAt(first.x, first.z))) return best;
        for (int turn = 0; turn < 8; turn++) {
            Axis axis = turn == 0 ? first : new Axis(seed, cx, cz, turn, ox, oz);
            int required = best == null ? 272 : best.start + best.end + 1;
            int start = axis.reach(manager, -1);
            if (start + axis.length < required) continue;
            int end = axis.reach(manager, 1);
            if (start + end < required) continue;
            best = new Plan(axis, start, end);
            if (start + end == 2 * axis.length) break;
        }
        return best;
    }

    // Cache misses too. Plans contain only geometry, so unloading the biome
    // provider releases its cache. Limit each provider to 64 recent regions.
    private static final class Regions extends LinkedHashMap<Long, Plan> {
        final long seed;
        Regions(long seed) { super(64, .75f, true); this.seed = seed; }
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<Long, Plan> entry) {
            return size() > 64;
        }
    }
    private static final WeakHashMap<WorldChunkManager, Regions> CACHE = new WeakHashMap<>();

    static Plan plan(World world, long seed, int cx, int cz, double[] basin) {
        boolean deep = false;
        for (double value : basin) if (value > .55) { deep = true; break; }
        if (!deep) return null;
        return regionalPlan(world, seed, cx, cz);
    }

    // Decoration reaches 14 blocks from its origin. Craters never approach a region boundary.
    static boolean barren(World world, long seed, int x, int z, int padding) {
        if (style(seed, x >> 9, z >> 9) != 0 || Math.abs((x & 511) - 256) > 144
                || Math.abs((z & 511) - 256) > 144) return false;
        Plan p = regionalPlan(world, seed, x >> 4, z >> 4);
        if (p == null || !p.crater()) return false;
        int dx = x - p.axis.x, dz = z - p.axis.z, radius = p.axis.radius + padding;
        return dx*dx + dz*dz <= radius*radius;
    }

    private static Plan regionalPlan(World world, long seed, int cx, int cz) {
        WorldChunkManager manager = world.getWorldChunkManager();
        long key = ((long)Math.floorDiv(cx, 32) << 32) | (Math.floorDiv(cz, 32) & 0xffffffffL);
        synchronized (CACHE) {
            Regions regions = CACHE.get(manager);
            if (regions == null || regions.seed != seed) {
                regions = new Regions(seed);
                CACHE.put(manager, regions);
            }
            if (!regions.containsKey(key)) regions.put(key, choose(manager, seed, cx, cz));
            return regions.get(key);
        }
    }

    // Snap the last few cross sections to the block grid. The dominant coordinate
    // of the local chord selects a row, even when the fault runs diagonally.
    static final class Tip {
        final int x, z, dx, dz;
        final boolean byX;

        Tip(Axis axis, int end) {
            int inner = end - Integer.signum(end) * 8;
            x = axis.x + (int)Math.round(end * axis.cos - axis.bend(end) * axis.sin);
            z = axis.z + (int)Math.round(end * axis.sin + axis.bend(end) * axis.cos);
            dx = axis.x + (int)Math.round(inner * axis.cos - axis.bend(inner) * axis.sin) - x;
            dz = axis.z + (int)Math.round(inner * axis.sin + axis.bend(inner) * axis.cos) - z;
            byX = Math.abs(dx) >= Math.abs(dz);
        }

        double cut(int wx, int wz, double profile) {
            int major = byX ? dx : dz, minor = byX ? dz : dx;
            int row = (byX ? wx - x : wz - z) * Integer.signum(major);
            if (row < 0) return 0;
            if (row > 3) return profile;
            int offset = byX ? wz - z : wx - x;
            if (offset != Math.round((double)row * minor / Math.abs(major))) return 0;
            return .016 + row * .011;
        }
    }

    // A short shelf above a steeper rock face. The bed has its own width.
    static double slope(double inset) {
        return .14 * smooth(inset / .45) + .86 * smooth((inset - .42) / .58);
    }

    // Reserve a rock collar too, so the small cave entrances cannot pierce the walls.
    static boolean[] carve(World world, long seed, int cx, int cz, int[] lower, int[] full,
                           double[] share, double[] basin) {
        return carve(world, seed, cx, cz, lower, full, share, basin, plan(world, seed, cx, cz, basin));
    }

    static boolean[] carve(World world, long seed, int cx, int cz, int[] lower, int[] full,
                           double[] share, double[] basin, Plan plan) {
        boolean[] reserved = new boolean[256];
        if (plan == null) return reserved;
        Axis axis = plan.axis;
        int dx0 = cx * 16 + 8 - axis.x, dz0 = cz * 16 + 8 - axis.z;
        if (plan.crater()) {
            carveCrater(world, seed, cx, cz, lower, full, basin, share, plan, reserved);
            return reserved;
        }
        if (Math.abs(dx0 * axis.cos + dz0 * axis.sin) > axis.length + 17
                || Math.abs(dz0 * axis.cos - dx0 * axis.sin) > axis.width + 39) return reserved;
        int start = plan.start, end = plan.end;
        long heatSeed = seed ^ Double.doubleToLongBits(axis.phase);
        int obsidian = Block.getIdFromBlock(Blocks.obsidian);
        Tip first = new Tip(axis, -start), last = new Tip(axis, end);
        int water = Block.getIdFromBlock(Blocks.water);
        int magma = Block.getIdFromBlock(CaveBlocks.magma);
        Block prismarine = OceanContent.prismarine();
        int deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        int stone = Block.getIdFromBlock(Blocks.stone);
        for (int col = 0; col < 256; col++) {
            if (basin[col] <= .55 || share[col] < .95) continue;
            int x = cx * 16 + (col & 15), z = cz * 16 + (col >> 4);
            int dx = x - axis.x, dz = z - axis.z;
            double along = dx * axis.cos + dz * axis.sin;
            double remaining = Math.min(start + along, end - along);
            if (remaining < -5) continue;
            double across = dz * axis.cos - dx * axis.sin - axis.bend(along);
            double distance = Math.abs(across);
            // Taper both edges along the actual coastline-clipped length. The
            // bed stays broad in the middle and closes inside the narrowing rim.
            double t = 1 - 2 * Math.max(0, remaining) / (start + end);
            double rim = plan.rim(remaining);
            if (distance > rim + 5 || !OceanFloor.deepOcean(world.getBiomeGenForCoords(x,z))) continue;
            reserved[col] = true;
            double halfBed = (axis.bed + Math.sin(along * .052 + axis.phase)) * (1 - t*t*t*t);
            double inset = rim > 0 ? (rim - distance) / (rim - halfBed) : 0;
            double face = axis.style == 2 ? smooth(inset)
                    : axis.style == 4 ? .36 * smooth(inset / .44) + .64 * smooth((inset - .55) / .45)
                    : slope(inset);
            double cut = face * smooth(remaining / 32);
            if (remaining < 16) cut = (along < 0 ? first : last).cut(x, z, cut);
            cut *= smooth((basin[col] - .65) / .27);
            double roll = Math.sin(axis.phase + along * .055);
            int bottom = (axis.style == 2 ? -33 : axis.style == 4 ? -48 : -46)
                    + (int)Math.round(5 * roll);
            int surface = cut >= .999
                    ? trenchSurface(heatSeed, x, z, across, halfBed, remaining, magma, obsidian) : 0;
            int bed = carveColumn(lower, full, col, cut, bottom, surface, water);
            if (remaining <= 34 || cut < .999 || bed != bottom) continue;
            int i = (bottom + 64) * 256 + col;
            if (lower[i + 256] != water || (lower[i]!=deep && lower[i]!=stone
                    && lower[i]!=magma && lower[i]!=obsidian)) continue;
            depositPrismarine(lower, i, plan, along, x, z, heatSeed, prismarine);
        }
        return reserved;
    }

    // Generate one layout per impact, independent of the order chunks arrive in.
    static final class Impact {
        final double[] bearing, curve;
        static final double CORE = .21;
        final long heatSeed;
        final int radius;
        final Block[] ores;

        Impact(Axis axis) {
            this(axis, new Block[]{
                    DeepOreConfig.enabled(DeepOreConfig.VANILLA[1]) ? CaveBlocks.ironOre : null,
                    Mf2Integration.deepOre("oreSilver"),
                    DeepOreConfig.enabled(DeepOreConfig.VANILLA[2]) ? CaveBlocks.goldOre : null,
                    Mf2Integration.deepOre("oreTungsten")});
        }

        Impact(Axis axis, Block[] palette) {
            radius = axis.radius;
            ores = palette;
            heatSeed = Double.doubleToLongBits(axis.phase) ^ 0x4D4554454F52L;
            Random random = new Random(heatSeed);
            int count = 6 + random.nextInt(5);
            bearing = new double[count];
            curve = new double[count];
            for (int i=0; i<count; i++) {
                bearing[i] = axis.phase + (i + random.nextDouble()*.48)*2*Math.PI/count;
                // Preserve the existing ore layout when upgrading partially explored craters.
                for (int skip=0; skip<3; skip++) random.nextDouble();
                curve[i] = 2*random.nextDouble()-1;
            }
        }

        int height(double r, double rough) {
            // A broad round crown blends into the broken rock outside its base.
            double q = Math.max(0,1-r*r/(CORE*CORE));
            return -37 + (int)Math.round(13*q*q + (rough-.5)*4*smooth(r/CORE));
        }

        boolean vent(int dx,int dz,double r) {
            if (r <= CORE || r >= 1) return false;
            // Independent block samples keep rock interspersed even at the foot of the dome.
            double fade = (1-r)/(1-CORE);
            return OceanCaves.blockSample(heatSeed,dx,0,dz) < .48*fade*fade;
        }

        void deposit(int[] lower,int index,int dx,int dz,int stone,int deep) {
            for (int i=0; i<bearing.length; i++) {
                Block ore=ores[i%ores.length];
                if (ore==null) continue;
                double c=Math.cos(bearing[i]), s=Math.sin(bearing[i]);
                double along=dx*c+dz*s, across=dz*c-dx*s;
                double offset=along-radius*(.106+.043*curve[i]);
                if (Math.abs(offset)>1.8 || Math.abs(across)>.84) continue;
                // Bury the ends while leaving a visible outcrop near the middle.
                for (int depth=Math.abs(offset)<.86 ? 0 : 1; depth<=1; depth++) {
                    int k=index-depth*256;
                    if (lower[k]==stone || lower[k]==deep) lower[k]=Block.getIdFromBlock(ore);
                }
            }
        }
    }

    private static void carveCrater(World world, long seed, int cx, int cz, int[] lower, int[] full,
                                    double[] basin, double[] share, Plan plan, boolean[] reserved) {
        Axis a = plan.axis;
        Impact impact = plan.impact;
        int deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        int stone = Block.getIdFromBlock(Blocks.stone);
        int water = Block.getIdFromBlock(Blocks.water), magma = Block.getIdFromBlock(CaveBlocks.magma);
        for (int col=0; col<256; col++) {
            int x = cx*16 + (col & 15), z = cz*16 + (col >> 4);
            int dx = x-a.x, dz = z-a.z;
            double distance = Math.sqrt(dx*dx + dz*dz);
            if (distance > a.radius+5 || basin[col] <= .55 || share[col] < .95
                    || !OceanFloor.deepOcean(world.getBiomeGenForCoords(x,z))) continue;
            reserved[col] = true;
            double rough = OceanCaves.noise(seed ^ 0x1C7AL, x/17., 0, z/17.);
            double r = distance / (a.radius - 5*rough);
            // A steep inner wall, debris apron and a low rebound peak in the centre.
            double cut = (.16*smooth((1-r)/.2) + .84*smooth((.84-r)/.48))
                    * smooth((basin[col]-.65)/.27);
            double radial = distance / a.radius;
            int bottom = impact.height(radial,rough);
            boolean vent = cut > 0 && impact.vent(dx,dz,radial);
            int bed = carveColumn(lower,full,col,cut,bottom,0,water);
            if (bed == Integer.MIN_VALUE) continue;
            if (bed == bottom && radial <= Impact.CORE) {
                // Build the entire raised mass from stone down to the local basin floor.
                int base = Math.min(bed-1,impact.height(1,rough));
                for (int y=bed; y>=base; y--) {
                    int i=(y+64)*256+col;
                    if (lower[i]==deep) lower[i]=stone;
                }
                impact.deposit(lower,(bed+64)*256+col,dx,dz,stone,deep);
            }
            if (vent) {
                int[] data = bed < 0 ? lower : full;
                int index = (bed+64)*256+col;
                if (data[index] == deep || data[index] == stone) data[index] = magma;
            }
        }
    }

    // Independent samples like the crater apron, with the fault axis as the heat source.
    static int trenchSurface(long seed, int x, int z, double across, double halfBed, double remaining,
                             int magma, int obsidian) {
        if (halfBed <= 0 || Math.abs(across) >= halfBed) return 0;
        double fade = (1 - Math.abs(across) / halfBed) * smooth((remaining - 32) / 32);
        double sample = OceanCaves.blockSample(seed, x, 0, z);
        if (sample < .48 * fade * fade) return magma;
        return sample < .48 * fade * fade + .22 * fade ? obsidian : 0;
    }

    // Each column independently reconstructs its nearest mound, even across chunk borders.
    private static void depositPrismarine(int[] lower, int i, Plan plan, double along, int x, int z,
                                          long seed, Block prismarine) {
        Axis axis = plan.axis;
        double cycle = Math.PI * 6;
        double peak = (Math.rint((axis.phase + along * .21) / cycle) * cycle - axis.phase) / .21;
        if (Math.abs(peak - along) > 7 || Math.min(plan.start + peak, plan.end - peak) <= 41) return;
        double offset = axis.bend(peak) + Math.min(2.5, axis.bed * .28) * Math.sin(axis.phase + peak * .095);
        int cx = axis.x + (int)Math.round(peak * axis.cos - offset * axis.sin);
        int cz = axis.z + (int)Math.round(peak * axis.sin + offset * axis.cos);
        int dx = x - cx, dz = z - cz;
        int distanceSq = dx * dx + dz * dz;
        if (distanceSq > 36) return;
        int pearl = Block.getIdFromBlock(CaveBlocks.pearlVein);
        if (prismarine == null) {
            if (distanceSq == 0) lower[i] = pearl;
            return;
        }
        double size = OceanCaves.blockSample(seed, cx, 1, cz);
        double rough = OceanCaves.noise(seed ^ 0x50524953L, x / 2.4, 0, z / 2.4) - .5;
        double radius = 3.2 + 1.5 * size + 2.5 * rough;
        double interior = 1 - Math.sqrt(distanceSq) / radius;
        if (interior <= 0) return;
        int rise = Math.max(1, (int)Math.round(1 + (2.5 + size) * interior + 1.6 * rough));
        // Leave a solid shell on top and on all four sides, including one-block bed steps.
        if (distanceSq <= 1) rise = Math.max(3, rise);
        for (int h = 0; h <= rise; h++) {
            double fleck = OceanCaves.blockSample(seed ^ 0xD4A7L, x, h, z);
            lower[i + h * 256] = distanceSq == 0 && h == 1 ? pearl
                    : BiomeCaves.id(prismarine, fleck < (h == 0 ? .62 : .32) ? 2 : 0);
        }
    }

    // Later geodes and rare caves can hollow out the rock again. Keep solid
    // replacements (ores, linings) and repair only newly opened cells.
    private static int oreId(Block ore) {
        return ore==null ? -1 : Block.getIdFromBlock(ore);
    }

    static void protectWalls(boolean[] reserved, int[] before, int[] full) {
        int water = Block.getIdFromBlock(Blocks.water);
        int deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        int stone = Block.getIdFromBlock(Blocks.stone);
        int magma = Block.getIdFromBlock(CaveBlocks.magma);
        int obsidian = Block.getIdFromBlock(Blocks.obsidian);
        int pearl = Block.getIdFromBlock(CaveBlocks.pearlVein);
        Block prismarine = OceanContent.prismarine();
        int iron=oreId(CaveBlocks.ironOre), gold=oreId(CaveBlocks.goldOre);
        int silver=oreId(Mf2Integration.deepOre("oreSilver")), tungsten=oreId(Mf2Integration.deepOre("oreTungsten"));
        int prism = prismarine == null ? -1 : Block.getIdFromBlock(prismarine);
        for (int col = 0; col < 256; col++) {
            if (!reserved[col]) continue;
            for (int i = 8 * 256 + col; i < before.length; i += 256) {
                if (before[i]==iron || before[i]==gold || before[i]==silver || before[i]==tungsten
                        || before[i] == magma || before[i] == obsidian || before[i] == pearl || (before[i] & 65535) == prism
                        || ((before[i] == deep || before[i] == stone)
                        && (full[i] == 0 || full[i] == water))) full[i] = before[i];
            }
        }
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    static int carveColumn(int[] lower, int[] full, int col, double cut, int bottom,
                            int surface, int water) {
        int top = 62;
        if (full[126 * 256 + col] == Block.getIdFromBlock(Blocks.ice)) top--;
        int floor = top;
        while (floor >= 0 && full[(floor + 64) * 256 + col] == water) floor--;
        if (top - floor < 12 || floor < 0) return Integer.MIN_VALUE;
        int target = floor - (int)Math.round((floor - bottom) * cut);

        // A buried lava lens must not veto an entire column. Flood its exposed
        // part and seal the contact below the bed. Still protect ores and structures.
        for (int y = floor; y >= target; y--) {
            int id = (y < 0 ? lower : full)[(y + 64) * 256 + col] & 65535;
            if (id == 0 || id == water) continue;
            Block b = Block.getBlockById(id);
            if (b == Blocks.lava || b == Blocks.flowing_lava || b == Blocks.flowing_water) continue;
            if (b != Blocks.stone && b != CaveBlocks.deepslate && b != Blocks.sand
                    && b != Blocks.gravel && b != Blocks.sandstone && b != Blocks.dirt && b != Blocks.clay) return Integer.MIN_VALUE;
        }
        for (int y = floor; y > target; y--) {
            int[] data = y < 0 ? lower : full;
            data[(y + 64) * 256 + col] = water;
        }
        // Close laterally exposed flooded and dry passages, including at Y=0.
        // The deepest possible floor is -53. Keep at least three blocks beneath it.
        int deep = Block.getIdFromBlock(CaveBlocks.deepslate);
        int stone = Block.getIdFromBlock(Blocks.stone);
        for (int y = target; y >= -56; y--) {
            int[] data = y < 0 ? lower : full;
            int i = (y + 64) * 256 + col;
            Block b = Block.getBlockById(data[i] & 65535);
            if (data[i] == 0 || data[i] == water || b == Blocks.flowing_water
                    || (y >= target - 3 && (b == Blocks.lava || b == Blocks.flowing_lava)))
                data[i] = y < 0 ? deep : stone;
        }
        if (surface != 0 && target == bottom) {
            int i = (target + 64) * 256 + col;
            int support = lower[i - 256] & 65535;
            if (support == Block.getIdFromBlock(CaveBlocks.deepslate) || support == Block.getIdFromBlock(Blocks.stone))
                lower[i] = surface;
        }
        return target;
    }
}
