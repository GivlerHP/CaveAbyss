package ru.givler.caveabyss.block;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import ru.givler.caveabyss.CaveAbyss;
import ru.givler.caveabyss.integration.mbo.MboIntegration;

import static ru.givler.caveabyss.block.CaveBlocks.*;

public final class CaveCreativeTab extends CreativeTabs {
    public static final CaveCreativeTab INSTANCE = new CaveCreativeTab();
    private final java.util.Map<BlockBase, Block[]> families = new java.util.LinkedHashMap<>();
    private final List<Block> extraOres = new ArrayList<>();
    private final List<Item> rawMetals = new ArrayList<>();

    private CaveCreativeTab() {
        super(CaveAbyss.ID);
    }

    void addFamily(BlockBase source, BlockBasicStairs stairs, BlockBasicSlab slab, BlockBasicWall wall) {
        families.put(source, new Block[] {stairs, slab, wall});
    }

    public void addOre(Block ore) {
        ore.setCreativeTab(this);
        extraOres.add(ore);
    }

    void addMetal(Item metal) {
        metal.setCreativeTab(this);
        rawMetals.add(metal);
    }

    @Override @SideOnly(Side.CLIENT)
    public Item getTabIconItem() {
        return Item.getItemFromBlock(deepslateBricks);
    }

    @Override @SideOnly(Side.CLIENT)
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void displayAllReleventItems(List list) {
        List<ItemStack> items = list;
        for (java.util.Map.Entry<BlockBase, Block[]> family : families.entrySet()) {
            Block[] parts = family.getValue();
            blocks(items, family.getKey(), parts[0], parts[1]);
            MboIntegration.addCreativeShapes(items, family.getKey().name);
            blocks(items, parts[2]);
        }

        blocks(items, reinforcedDeepslate, coalOre, ironOre, goldOre, redstoneOre, lapisOre, diamondOre, emeraldOre);
        for (Block ore : extraOres) blocks(items, ore);
        for (Item metal : rawMetals) items.add(new ItemStack(metal));

        blocks(items, buddingAmethyst);
        blocks(items, amethystBuds);
        items.add(new ItemStack(amethystShard));
        blocks(items, aquamarineBuds);
        blocks(items, pointedDripstone, brittleIce, icicle, iceCrystal);

        blocks(items, rootedDirt, mud, mossBlock, mossCarpet, paleMossBlock, paleMossCarpet,
                paleHangingMoss, hangingRoots, glowLichen, sporeBlossom, smallDripleaf, bigDripleaf, dryGrass);
        items.add(new ItemStack(glowBerries));

        blocks(items, seagrass, tallSeagrass, kelp, magma, pearlVein);
        items.add(new ItemStack(abyssalPearl));
    }

    @SideOnly(Side.CLIENT)
    private void blocks(List<ItemStack> items, Block... blocks) {
        for (Block block : blocks) {
            if (block != null) block.getSubBlocks(Item.getItemFromBlock(block), this, items);
        }
    }
}
