package ru.givler.caveabyss.world;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.WeightedRandom;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraft.world.World;
import net.minecraftforge.common.ChestGenHooks;

/** Each Forge category is one weighted choice, with an independent chance per chest. */
public final class OceanLoot {
    public static final String SUPPLY="CaveAbyssShipSupply", MAP="CaveAbyssShipMap",
        TREASURE="CaveAbyssShipTreasure", RUIN="CaveAbyssOceanRuin", BURIED="CaveAbyssBuriedTreasure";
    public static final String MARINE="CaveAbyssOceanFind", RUIN_GEAR="CaveAbyssRuinGear";
    private static final String BITS="CaveAbyssFittings", TACKLE=RUIN+"Tackle", SAILOR=RUIN+"Sailor",
        DEBRIS=RUIN+"Debris", FINDS=RUIN+"Finds", RATION=SUPPLY+"Ration", FIBRES=SUPPLY+"Fibres",
        LETTER=MAP+"Letter", INSTRUMENT=MAP+"Instrument", EFFECTS=MAP+"Effects",
        RIGGING=TREASURE+"Rigging", CARGO=TREASURE+"Cargo", VALUABLES=TREASURE+"Valuables",
        PERSONAL=BURIED+"Personal", KEEPSAKE=BURIED+"Keepsake", CRAFT=BURIED+"Craft", STASH=BURIED+"Stash";

    static void register() {
        FMLCommonHandler.instance().bus().register(new TreasureMaps.Events());
        registerTables();
    }

    private static Item mf(String name) {
        return GameRegistry.findItem("minefantasy2",name);
    }

    static void registerTables() {
        Item strip=mf("MF_Com_leather_strip"), gear=mf("MF_Com_bronze_gears");
        Item hinge=mf("MF_Com_hinge"), rivet=mf("MF_Com_rivet");
        Item rope=GameRegistry.findItem("Growthcraft","grc.rope");
        Item salt=GameRegistry.findItem("Growthcraft","grccore.salt");
        Item shell=GameRegistry.findItem("mbo","nautilus_shell");
        Item gems=GameRegistry.findItem("BiomesOPlenty","gems");
        add(BITS,mf("MF_Com_nail"),2,5,40);
        add(BITS,rivet,1,3,30);
        add(BITS,hinge,1,1,20);
        add(BITS,gear,1,1,10);

        add(MARINE,Items.fish,0,1,2,35);
        add(MARINE,Items.fish,1,1,2,25);
        add(MARINE,Items.fish,3,1,1,15);
        add(MARINE,GameRegistry.findItem("mbo","turtle_scute"),1,1,15);
        add(MARINE,shell,1,1,10);
        add(TACKLE,Items.string,1,3,25);
        add(TACKLE,Items.leather,1,2,20);
        add(TACKLE,strip,1,2,20);
        add(TACKLE,Items.lead,1,1,15);
        add(TACKLE,rope,1,2,20);
        add(SAILOR,salt,1,2,40);
        add(SAILOR,GameRegistry.findItem("GardenCore","wax"),1,2,25);
        add(SAILOR,mf("MF_Aid_bandage_crude"),1,1,20);
        add(SAILOR,Items.name_tag,1,1,5);
        add(SAILOR,Items.paper,1,2,10);
        add(DEBRIS,Items.flint,1,3,40);
        add(DEBRIS,Items.bone,1,3,35);
        add(DEBRIS,Items.coal,1,3,25);
        add(FINDS,Items.gold_nugget,1,3,35);
        add(FINDS,gems,6,1,1,10);
        add(FINDS,Items.emerald,1,1,15);
        add(FINDS,Items.experience_bottle,1,1,20);
        add(FINDS,Items.dye,1,2,20);
        add(RUIN,mf("MF_Com_ingotCopper"),1,2,40);
        add(RUIN,mf("MF_Com_ingotTin"),1,2,25);
        add(RUIN,Items.iron_ingot,1,2,20);
        add(RUIN,mf("MF_Com_ingotBronze"),1,2,10);
        add(RUIN,mf("MF_Com_ingotSilver"),1,1,5);
        add(RUIN_GEAR,Items.fishing_rod,1,1,50);
        add(RUIN_GEAR,Items.chainmail_boots,1,1,25);
        add(RUIN_GEAR,GameRegistry.findItem("mbo","turtle_helmet"),1,1,25);

        add(SUPPLY,Items.wheat,2,6,30);
        add(SUPPLY,Items.potato,1,4,25);
        add(SUPPLY,Items.carrot,1,4,25);
        add(SUPPLY,salt,1,3,20);
        add(RATION,Items.rotten_flesh,1,4,45);
        add(RATION,Items.cooked_fished,1,2,35);
        add(RATION,Items.bread,1,1,20);
        add(FIBRES,Items.string,1,3,40);
        add(FIBRES,strip,1,3,35);
        add(FIBRES,mf("MF_Com_thread"),1,2,25);

        add(MAP,Items.paper,2,6,65);
        add(MAP,Items.book,1,2,35);
        add(LETTER,Items.feather,1,3,45);
        add(LETTER,Items.dye,1,2,55);
        add(INSTRUMENT,Items.compass,1,1,65);
        add(INSTRUMENT,Items.clock,1,1,35);
        add(EFFECTS,Items.glass_bottle,1,2,70);
        add(EFFECTS,Items.name_tag,1,1,30);

        add(RIGGING,Items.string,2,5,30);
        add(RIGGING,strip,1,3,35);
        add(RIGGING,Items.lead,1,1,15);
        add(RIGGING,rope,1,3,20);
        add(CARGO,Items.leather,1,3,35);
        add(CARGO,Items.paper,1,4,25);
        add(CARGO,Items.dye,4,1,3,25);
        add(CARGO,Items.gunpowder,1,2,15);
        add(VALUABLES,Items.gold_nugget,2,5,60);
        add(VALUABLES,gems,6,1,1,10);
        add(VALUABLES,Items.emerald,1,1,30);
        add(TREASURE,Items.diamond,1,1,15);
        add(TREASURE,mf("loot_sack_uc"),1,1,40);
        add(TREASURE,Items.clock,1,1,20);
        add(TREASURE,Items.experience_bottle,1,1,25);

        add(PERSONAL,Items.book,1,1,60);
        add(PERSONAL,Items.compass,1,1,25);
        add(PERSONAL,Items.clock,1,1,15);
        add(BURIED,Items.emerald,1,2,35);
        add(BURIED,shell,1,1,30);
        add(BURIED,Items.gold_nugget,3,6,35);
        add(KEEPSAKE,Items.dye,4,2,4,40);
        add(KEEPSAKE,Items.experience_bottle,1,2,35);
        add(KEEPSAKE,Items.name_tag,1,1,25);
        add(CRAFT,gear,1,2,35);
        add(CRAFT,hinge,1,2,30);
        add(CRAFT,rivet,2,4,35);
        add(STASH,Items.diamond,1,1,25);
        add(STASH,mf("loot_sack_uc"),1,1,35);
        add(STASH,mf("loot_sack_rare"),1,1,10);
        add(STASH,mf("MF_Com_talisman_lesser"),1,1,30);
    }

    public static void add(String table,Item item,int min,int max,int weight) {
        add(table,item,0,min,max,weight);
    }

    private static void add(String table,Item item,int meta,int min,int max,int weight) {
        if (item!=null) ChestGenHooks.addItem(table,new WeightedRandomChestContent(new ItemStack(item,1,meta),min,max,weight));
    }

    private final Random rng;
    private final List<ItemStack> rewards=new ArrayList<ItemStack>();

    OceanLoot(Random rng) {
        this.rng=rng;
    }

    static void fill(TileEntityChest chest,String marker,Random rng) {
        fill(chest,marker,rng,false,false);
    }

    static void fill(TileEntityChest chest,String marker,Random rng,boolean large,boolean beach) {
        for (int i=0;i<chest.getSizeInventory();i++) if (chest.getStackInSlot(i)!=null) return;
        int tier=beach || "buried".equals(marker) ? 0 : depthTier(chest);
        OceanLoot loot=new OceanLoot(rng);
        if (loot.roll(marker,large,tier)) loot.rewards.add(TreasureMaps.create(chest.getWorldObj(),chest.xCoord,chest.zCoord,rng));
        loot.scatter(chest);
        chest.markDirty();
    }

    // Look down from the ocean surface in this column only. Ship decks can cover the chest.
    static int depthTier(TileEntityChest chest) {
        World world=chest.getWorldObj();
        for (int y=62;y>=chest.yCoord+12;y--) {
            Material material=world.getBlock(chest.xCoord,y,chest.zCoord).getMaterial();
            if (material==Material.water || material==Material.ice) return y-chest.yCoord>=24 ? 2 : 1;
        }
        return 0;
    }

    // Return whether this chest also needs a map with a persistent destination.
    boolean roll(String marker,boolean large,int tier) {
        switch (marker) {
            case "supply_chest":
                pick(SUPPLY,100);
                pick(RATION,90);
                pick(FIBRES,85);
                pick(BITS,80+10*tier);
                if (chance(70+15*tier)) rewards.add(new ItemStack(Items.coal,between(3,6)));
                if (chance(12)) wear(new ItemStack(Items.leather_boots));
                break;
            case "map_chest":
                pick(MAP,100);
                pick(LETTER,80);
                pick(INSTRUMENT,35+10*tier);
                pick(EFFECTS,30);
                return true;
            case "treasure_chest":
                metals(false,tier);
                pick(RIGGING,100);
                pick(CARGO,95);
                pick(BITS,75);
                pick(VALUABLES,65);
                pick(TREASURE,14);
                break;
            case "buried":
                metals(true,0);
                pick(PERSONAL,100);
                pick(BURIED,100);
                pick(KEEPSAKE,90);
                pick(CRAFT,75);
                pick(STASH,28);
                break;
            default:
                pick(MARINE,100);
                pick(TACKLE,100);
                pick(BITS,large?100:70);
                if (!large) pick(SAILOR,35);
                pick(DEBRIS,large?80:45);
                pick(FINDS,large?60:30);
                draw(RUIN,large?60+10*tier:35+5*tier,large,tier);
                draw(RUIN_GEAR,large?8+4*tier:4+3*tier,false,0);
                return rng.nextInt(3)==0;
        }
        return false;
    }

    private boolean chance(int percent) {
        return percent>=100 || rng.nextInt(100)<percent;
    }

    private int between(int min,int max) {
        return min+rng.nextInt(max-min+1);
    }

    private void pick(String table,int percent) {
        draw(table,percent,false,0);
    }

    private void draw(String table,int percent,boolean large,int tier) {
        if (!chance(percent)) return;
        WeightedRandomChestContent[] choices=ChestGenHooks.getItems(table,rng);
        if (choices.length==0) return; // e.g. fittings without MineFantasy
        WeightedRandomChestContent choice=(WeightedRandomChestContent)WeightedRandom.getRandomItem(rng,choices);
        ItemStack stack=choice.theItemId.copy();
        int min=choice.theMinimumChanceToGenerateItem, max=choice.theMaximumChanceToGenerateItem;
        if (large) {
            max++;
            if (tier==2 && stack.getItem()!=mf("MF_Com_ingotSilver")) {
                min++;
                max++;
            }
        }
        stack.stackSize=between(min,max);
        if (RUIN_GEAR.equals(table)) wear(stack);
        else rewards.add(stack);
    }

    private void wear(ItemStack stack) {
        if (stack.isItemStackDamageable()) stack.setItemDamage(Math.round(stack.getMaxDamage()*between(25,60)/100F));
        if (stack.getItem()==Items.fishing_rod) stack.addEnchantment(Enchantment.field_151369_A,1); // Lure I
        rewards.add(stack);
    }

    private static final int[][][] SHIP_BARS={
        {{2,4},{2,3},{1,3}}, {{3,4},{2,3},{1,3}}, {{3,4},{3,4},{2,2}}
    };
    private static final int[][] BURIED_BARS={{3,5},{3,5},{2,4},{2,4}};

    private void metals(boolean buried,int tier) {
        int[][] amounts=buried ? BURIED_BARS : SHIP_BARS[tier];
        List<Item> available=new ArrayList<Item>();
        available.add(Items.iron_ingot);
        for (String name:new String[]{"Copper","Tin","Bronze"}) {
            Item metal=mf("MF_Com_ingot"+name);
            if (metal!=null && !available.contains(metal)) available.add(metal);
        }
        int roll=rng.nextInt(100);
        Item rare=roll<(buried?15:7) ? mf("MF_Com_ingotSilver") : roll<(buried?25:10) ? Items.gold_ingot : null;
        for (int i=0;i<amounts.length;i++) {
            if (rare!=null && i==amounts.length-1) {
                rewards.add(new ItemStack(rare,buried || tier==2 ? 2 : between(1,2)));
            } else {
                // Keep the total even in a standalone install with only vanilla iron.
                Item metal=available.isEmpty() ? Items.iron_ingot : available.remove(rng.nextInt(available.size()));
                rewards.add(new ItemStack(metal,between(amounts[i][0],amounts[i][1])));
            }
        }
    }

    void scatter(TileEntityChest chest) {
        List<Integer> slots=new ArrayList<Integer>();
        for (int i=0;i<chest.getSizeInventory();i++) slots.add(i);
        Collections.shuffle(slots,rng);
        // Reserve space for all remaining rewards before choosing whole piles, pairs or singles.
        int spare=slots.size();
        for (ItemStack stack:rewards) {
            int limit=Math.min(chest.getInventoryStackLimit(),stack.getMaxStackSize());
            spare-=(stack.stackSize+limit-1)/limit;
        }
        int next=0;
        for (ItemStack stack:rewards) {
            int limit=Math.min(chest.getInventoryStackLimit(),stack.getMaxStackSize());
            while (stack.stackSize>limit) chest.setInventorySlotContents(slots.get(next++),stack.splitStack(limit));
            if (stack.stackSize>1 && spare>0) {
                int mode=rng.nextInt(100);
                if (mode>=80) {
                    while (stack.stackSize>1 && spare>0) {
                        chest.setInventorySlotContents(slots.get(next++),stack.splitStack(1));
                        spare--;
                    }
                } else if (mode>=30) {
                    chest.setInventorySlotContents(slots.get(next++),stack.splitStack(between(1,stack.stackSize-1)));
                    spare--;
                }
            }
            chest.setInventorySlotContents(slots.get(next++),stack);
        }
    }
}
