package ru.givler.caveabyss.world;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/**
 * Surface features of a biome that its caves should echo. For Biomes O' Plenty the values
 * are read from the biome's own decorator settings (OverworldBiomeFeatures via
 * BiomeFeatures.getFeature), so poison-lake biomes get poison pools underground,
 * quicksand biomes get quicksand pits, and so on, without a hand-written biome list.
 */
public final class BiomeTraits {
    static final BiomeTraits EMPTY = new BiomeTraits();
    private static final Map<Integer, BiomeTraits> CACHE = new HashMap<Integer, BiomeTraits>();
    private static Field decoratorField;
    private static boolean blocksLookedUp;
    static Block poison, bopMud, driedDirt, bopMushrooms;

    int poisonLakes, waterLakes, lavaLakes, mud, cobwebs, roots, berries, dryPlants, lilies, spikes;
    boolean quicksand;
    /** Distinctive biome soil (dried dirt, ash...) to echo on cave floors; null for ordinary soil. */
    Block soil;

    boolean special() {
        return poisonLakes > 0 || lavaLakes > 0 || quicksand || soil != null || cobwebs > 0;
    }

    public static synchronized BiomeTraits of(BiomeGenBase biome) {
        if (biome == null) return EMPTY;
        BiomeTraits cached = CACHE.get(biome.biomeID);
        if (cached != null) return cached;
        lookupBlocks();
        BiomeTraits traits = new BiomeTraits();
        Object features = bopFeatures(biome);
        if (features != null) {
            traits.poisonLakes = feature(features, "poisonLakesPerChunk");
            traits.waterLakes = feature(features, "waterLakesPerChunk");
            traits.lavaLakes = feature(features, "lavaLakesPerChunk");
            traits.mud = feature(features, "mudPerChunk");
            traits.cobwebs = feature(features, "cobwebsPerChunk") + feature(features, "cobwebNestsPerChunk");
            traits.roots = feature(features, "rootsPerChunk");
            traits.berries = feature(features, "berryBushesPerChunk");
            traits.dryPlants = feature(features, "desertGrassPerChunk") + feature(features, "tinyCactiPerChunk")
                    + feature(features, "desertSproutsPerChunk");
            traits.lilies = feature(features, "bopLilyPerChunk") + feature(features, "algaePerChunk");
            traits.spikes = feature(features, "stalagmitesPerChunk") + feature(features, "stalactitesPerChunk");
            traits.quicksand = flag(features, "generateQuicksand") || flag(features, "generateQuagmire");
        }
        Block filler = biome.fillerBlock;
        if (filler != null && filler != Blocks.dirt && filler != Blocks.stone && filler != Blocks.sand
                && filler != Blocks.sandstone && filler != Blocks.gravel && filler != Blocks.grass
                && filler.getMaterial().isSolid() && !filler.hasTileEntity(0)) {
            traits.soil = filler;
        }
        if (traits.soil == null && driedDirt != null && biome.topBlock == driedDirt) traits.soil = driedDirt;
        CACHE.put(biome.biomeID, traits);
        return traits;
    }

    private static Object bopFeatures(BiomeGenBase biome) {
        if (!Loader.isModLoaded("BiomesOPlenty")) return null;
        try {
            if (decoratorField == null) {
                for (Field field : BiomeGenBase.class.getDeclaredFields())
                    if (BiomeDecorator.class.isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        decoratorField = field;
                        break;
                    }
            }
            Object decorator = decoratorField == null ? null : decoratorField.get(biome);
            if (decorator == null) return null;
            for (Class<?> type = decorator.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    Field field = type.getDeclaredField("bopFeatures");
                    field.setAccessible(true);
                    return field.get(decorator);
                } catch (NoSuchFieldException ignored) { }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static Object raw(Object features, String name) {
        try {
            Method method = features.getClass().getMethod("getFeature", String.class);
            return method.invoke(features, name);
        } catch (Exception exception) {
            return null;
        }
    }

    private static int feature(Object features, String name) {
        Object value = raw(features, name);
        return value instanceof Integer ? (Integer) value : 0;
    }

    private static boolean flag(Object features, String name) {
        Object value = raw(features, name);
        return value instanceof Boolean && (Boolean) value;
    }

    private static void lookupBlocks() {
        if (blocksLookedUp) return;
        blocksLookedUp = true;
        Fluid fluid = FluidRegistry.getFluid("poison");
        if (fluid != null && fluid.getBlock() != null) poison = fluid.getBlock();
        if (Loader.isModLoaded("BiomesOPlenty")) {
            bopMud = GameRegistry.findBlock("BiomesOPlenty", "mud");       // meta 1 = quicksand
            driedDirt = GameRegistry.findBlock("BiomesOPlenty", "driedDirt");
            bopMushrooms = GameRegistry.findBlock("BiomesOPlenty", "mushrooms");
        }
    }
}
