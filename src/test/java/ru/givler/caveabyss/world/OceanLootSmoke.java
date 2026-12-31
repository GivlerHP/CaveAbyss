package ru.givler.caveabyss.world;

import cpw.mods.fml.common.registry.GameRegistry;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;
import ru.givler.caveabyss.item.ItemTreasureMap;

final class OceanLootSmoke {
    private static final int N=10000;
    private static final Set<Item> metals=new HashSet<Item>();
    private static Item silver, gems, sack, helmet, scute, shell, shard, crystals;

    static void check(Grid world) throws Exception {
        // Register stand-ins under the pack's registry IDs in this isolated Forge process.
        Method add=Item.itemRegistry.getClass().getDeclaredMethod("addObjectRaw",int.class,String.class,Object.class);
        add.setAccessible(true);
        int id=30000;
        for (String name:new String[]{"MF_Com_ingotCopper","MF_Com_ingotBronze","MF_Com_ingotTin","MF_Com_ingotSilver",
                "MF_Com_hinge","MF_Com_rivet","MF_Com_nail","MF_Com_bronze_gears","MF_Com_leather_strip","MF_Com_thread",
                "MF_Com_talisman_lesser","MF_Aid_bandage_crude","loot_sack_uc","loot_sack_rare"})
            add.invoke(Item.itemRegistry,id++,"minefantasy2:"+name,new Item());
        for (String name:new String[]{"BiomesOPlenty:gems","GardenCore:wax","Growthcraft:grc.rope","Growthcraft:grccore.salt",
                "mbo:turtle_scute","mbo:nautilus_shell","mbo:prismarine_shard","mbo:prismarine_crystals"})
            add.invoke(Item.itemRegistry,id++,name,new Item());
        helmet=new Item().setMaxDamage(150).setMaxStackSize(1);
        add.invoke(Item.itemRegistry,id,"mbo:turtle_helmet",helmet);
        silver=GameRegistry.findItem("minefantasy2","MF_Com_ingotSilver");
        sack=GameRegistry.findItem("minefantasy2","loot_sack_rare");
        gems=GameRegistry.findItem("BiomesOPlenty","gems");
        scute=GameRegistry.findItem("mbo","turtle_scute");
        shell=GameRegistry.findItem("mbo","nautilus_shell");
        shard=GameRegistry.findItem("mbo","prismarine_shard");
        crystals=GameRegistry.findItem("mbo","prismarine_crystals");
        metals.add(Items.iron_ingot);
        metals.add(Items.gold_ingot);
        for (String name:new String[]{"Copper","Bronze","Tin","Silver"})
            metals.add(GameRegistry.findItem("minefantasy2","MF_Com_ingot"+name));
        if (metals.contains(null) || metals.size()!=6 || gems==null || sack==null) throw new AssertionError("Registry");
        OceanLoot.registerTables();
        checkFill(world);
        templates(world);
        Random rng=new Random(32475);
        for (int tier=0;tier<3;tier++) {
            sample(rng,"chest",false,tier);
            sample(rng,"chest",true,tier);
            sample(rng,"map_chest",false,tier);
            sample(rng,"supply_chest",false,tier);
            sample(rng,"treasure_chest",false,tier);
        }
        sample(rng,"buried",false,0);
    }

    /** Keep only the chest blocks placed by the real ship and ruin palettes. */
    static final class Grid extends OceanSmoke.OceanWorld {
        java.util.Map<String,TileEntityChest> chests;

        @Override public net.minecraft.block.Block getBlock(int x,int y,int z) {
            return getTileEntity(x,y,z)==null ? super.getBlock(x,y,z) : net.minecraft.init.Blocks.chest;
        }

        @Override public TileEntityChest getTileEntity(int x,int y,int z) {
            return chests==null ? null : chests.get(x+","+y+","+z);
        }

        @Override public boolean setBlock(int x,int y,int z,net.minecraft.block.Block b,int meta,int flags) {
            if (chests==null) return false;
            if (b==net.minecraft.init.Blocks.chest) {
                TileEntityChest c=chest(this,y);
                c.xCoord=x;
                c.zCoord=z;
                chests.put(x+","+y+","+z,c);
            }
            return true;
        }
    }

    private static void templates(Grid w) {
        w.difficultySetting=net.minecraft.world.EnumDifficulty.PEACEFUL;
        Random rng=new Random(5142);
        int ruins=0,charts=0,cargo=0,supply=0;
        for (String name:OceanTemplates.ALL.keySet()) {
            if (name.contains("cracked") || name.contains("mossy")) continue;
            OceanTemplates t=OceanTemplates.ALL.get(name);
            boolean ship=OceanTemplates.SHIPS.contains(name);
            for (int rotation=0;rotation<4;rotation++) {
                w.chests=new java.util.HashMap<>();
                t.place(w,rng,0,40,0,rotation,1,true,name.contains("warm"));
                t.populate(w,rng,0,40,0,rotation);
                for (TileEntityChest c:w.chests.values()) {
                    int count=0;
                    boolean chart=false,food=false,bars=false,marine=false;
                    for (int i=0;i<c.getSizeInventory();i++) {
                        ItemStack s=c.getStackInSlot(i);
                        if (s==null) continue;
                        count++;
                        Item item=s.getItem();
                        chart|=item==ItemTreasureMap.INSTANCE;
                        bars|=metals.contains(item);
                        marine|=item==Items.fish || item==scute || item==shell;
                        food|=item==Items.wheat || item==Items.carrot || item==Items.potato
                                || item==GameRegistry.findItem("Growthcraft","grccore.salt");
                    }
                    if (count==0 || ship==marine) throw new AssertionError("Unfilled or wrong pool "+name);
                    if (!ship) ruins++;
                    else if (chart) charts++;
                    else if (bars) cargo++;
                    else if (food) supply++;
                    else throw new AssertionError("Unexpected ship chest "+name);
                }
            }
        }
        w.chests=null;
        if (ruins!=96 || charts!=64 || cargo!=56 || supply!=56)
            throw new AssertionError("Template chests "+ruins+" "+charts+" "+cargo+" "+supply);
        System.out.println("Ship and ruin palettes: 272 populated chests across four rotations");
    }

    private static TileEntityChest chest(World world,int y) {
        TileEntityChest c=new TileEntityChest() {
            @Override public void markDirty() { }
        };
        c.setWorldObj(world);
        c.yCoord=y;
        return c;
    }

    private static void checkFill(World world) {
        for (int d:new int[]{0,11,12,23,24,26}) {
            if (OceanLoot.depthTier(chest(world,62-d))!=d/12) throw new AssertionError("Depth "+d);
        }
        TileEntityChest c=chest(world,38);
        OceanLoot.fill(c,"map_chest",new Random(321),false,false);
        int maps=0;
        for (int i=0;i<27;i++) {
            ItemStack item=c.getStackInSlot(i);
            if (item==null || item.getItem()!=ItemTreasureMap.INSTANCE) continue;
            maps++;
            if (world.loadItemData(MapData.class,"map_"+item.getItemDamage())==null
                    || !item.getTagCompound().hasKey("TreasureX") || !item.getTagCompound().hasKey("TreasureZ"))
                throw new AssertionError("Missing map data");
        }
        if (maps!=1) throw new AssertionError("Navigator map");
        for (int seed=0;seed<50;seed++) {
            TileEntityChest a=chest(world,38), b=chest(world,53);
            OceanLoot.fill(a,"treasure_chest",new Random(seed),false,true);
            OceanLoot.fill(b,"treasure_chest",new Random(seed),false,false);
            OceanLoot.fill(a,"buried",new Random(seed));
            for (int i=0;i<27;i++) if (!ItemStack.areItemStacksEqual(a.getStackInSlot(i),b.getStackInSlot(i)))
                throw new AssertionError("Beach bonus or double fill");
        }
    }

    private static void rate(String label,int count,double percent) {
        if (Math.abs(count-N*percent/100)>N*.02) throw new AssertionError(label+" "+count+" expected "+percent+"%");
    }

    private static void sample(Random rng,String marker,boolean big,int tier) {
        boolean cache=marker.equals("buried"), cargo=marker.equals("treasure_chest"), ruin=marker.equals("chest");
        int total=0,low=100,high=0,rare=0,sacks=0,sapphires=0,gear=0,bars=0,maps=0,instruments=0,fuel=0;
        int whole=0,pair=0,singles=0;
        for (int n=0;n<N;n++) {
            OceanLoot loot=new OceanLoot(rng);
            if (loot.roll(marker,big,tier)) maps++;
            TileEntityChest c=new TileEntityChest();
            loot.scatter(c);
            Set<Item> types=new HashSet<Item>();
            int count=0,special=0,equipment=0,marine=0,slots=0,coal=0,coalSlots=0;
            for (int i=0;i<27;i++) {
                ItemStack stack=c.getStackInSlot(i);
                if (stack==null) continue;
                slots++;
                Item item=stack.getItem();
                if (stack.stackSize<1 || stack.stackSize>stack.getMaxStackSize() || item==shard || item==crystals)
                    throw new AssertionError("Invalid stack");
                if (metals.contains(item)) {
                    types.add(item);
                    count+=stack.stackSize;
                    if (item==Items.gold_ingot || item==silver) special+=stack.stackSize;
                }
                if (item==sack) sacks+=stack.stackSize;
                if (item==gems) {
                    if (stack.getItemDamage()!=6 || stack.stackSize!=1) throw new AssertionError("Sapphire");
                    sapphires++;
                }
                if (item==Items.coal) { coal+=stack.stackSize; coalSlots++; }
                if (item==Items.clock || item==Items.compass) instruments++;
                if (item==Items.fish || item==shell || item==scute) marine+=stack.stackSize;
                if (item==Items.fishing_rod || item==Items.chainmail_boots || item==helmet || item==Items.leather_boots) {
                    if (stack.getItemDamage()<Math.round(stack.getMaxDamage()*.25F)
                            || stack.getItemDamage()>Math.round(stack.getMaxDamage()*.60F)
                            || (item==Items.fishing_rod && !stack.isItemEnchanted())) throw new AssertionError("Wear");
                    equipment++;
                }
            }
            if (slots==0 || equipment>1) throw new AssertionError("Empty or repeated gear");
            if (cargo || cache) {
                if (types.size()!=(cache?4:3) || special>2 || (special>0 && (cache || tier==2) && special!=2))
                    throw new AssertionError("Metal variety");
            } else if (ruin) {
                if (marine<1 || marine>2 || types.size()>1 || count>(big?(tier==2?4:3):2)
                        || special>(big?2:1) || (big && tier==2 && count==1 && special==0))
                    throw new AssertionError("Ruin rewards");
            } else if (count>0) throw new AssertionError("Unexpected ingots");
            if (coal>0 && !ruin) {
                if (coal<3 || coal>6) throw new AssertionError("Lost fuel");
                fuel++;
                if (coalSlots==1) whole++;
                else if (coalSlots==2) pair++;
                else if (coalSlots==coal) singles++;
                else throw new AssertionError("Invalid split");
            }
            if (special>0) rare++;
            if (count>0) bars++;
            gear+=equipment;
            total+=count;
            low=Math.min(low,count);
            high=Math.max(high,count);
        }
        if (cargo || cache) {
            if (low!=(cache?10:tier==2?8:5+tier) || high!=(cache?18:10)) throw new AssertionError("Range "+low+".."+high);
            rate("Rare metals",rare,cache?25:10);
        }
        if (ruin) {
            rate("Ruin metal",bars,big?60+tier*10:35+tier*5);
            rate("Gear",gear,big?8+tier*4:4+tier*3);
            rate("Map",maps,100D/3);
        } else if (maps!=(marker.equals("map_chest")?N:0)) throw new AssertionError("Map guarantee");
        if (marker.equals("map_chest")) rate("Navigation",instruments,35+tier*10);
        if (marker.equals("supply_chest")) {
            rate("Coal",fuel,70+tier*15);
            rate("Boots",gear,12);
            if (tier==2) {
                rate("Whole",whole,30);
                rate("Pairs",pair,50);
                rate("Singles",singles,20);
            }
        }
        if (!cache && sacks>0) throw new AssertionError("Rare sack outside buried treasure");
        if (cache) rate("Rare sack",sacks,2.8);
        rate("Sapphire",sapphires,ruin?(big?6:3):cargo?6.5:0);
        System.out.println(marker+(big?" large":"")+" tier="+tier+" n="+N+" bars="+low+".."+high+" avg="+(total/(double)N)
                +" withBars="+bars+" rare="+rare+" gems="+sapphires+" gear="+gear+" maps="+maps+" sacks="+sacks);
    }
}
