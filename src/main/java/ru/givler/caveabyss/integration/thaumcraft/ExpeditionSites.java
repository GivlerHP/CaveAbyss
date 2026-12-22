package ru.givler.caveabyss.integration.thaumcraft;

import java.lang.reflect.Method;
import net.minecraft.tileentity.TileEntityChest;

/** Optional server integration. Older installations have no excavation registry. */
public final class ExpeditionSites {
    private static final Method REGISTER=lookup();
    private static Method lookup(){
        try{
            return Class.forName("thaumcraft.common.expedition.Excavations").getMethod("register",TileEntityChest.class,String.class);
        }catch(ClassNotFoundException | NoSuchMethodException | LinkageError absent){return null;}
    }
    public static void record(TileEntityChest chest,String kind){
        if(REGISTER==null)return;
        try{REGISTER.invoke(null,chest,kind);}
        catch(ReflectiveOperationException error){
            org.apache.logging.log4j.LogManager.getLogger("ExpeditionSites").warn("Could not register {}",kind,error);
        }
    }
}
