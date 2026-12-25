package ru.givler.caveabyss.client;

import java.util.Arrays;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.MapData;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.RenderItemInFrameEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;
import ru.givler.caveabyss.item.ItemTreasureMap;

/** Vanilla handles the hands and map packets. Draw the paper, surveyed terrain and markers separately. */
public final class TreasureMapRenderer implements IItemRenderer {
    private static ResourceLocation sprite(String name) {
        return new ResourceLocation("caveabyss","textures/map/"+name+".png");
    }

    private static final ResourceLocation PAPER=sprite("map_background");
    private static final ResourceLocation GRID=sprite("map_background_checkerboard");
    private static final ResourceLocation CROSS=sprite("decorations/red_x");
    private static final ResourceLocation PLAYER=sprite("decorations/player");
    private static final ResourceLocation EDGE=sprite("decorations/player_off_map");
    private static final ResourceLocation FAR=sprite("decorations/player_off_limits");
    private final byte[] previous=new byte[128*128];
    private DynamicTexture terrain;
    private ResourceLocation terrainId;

    public static void register() {
        TreasureMapRenderer renderer=new TreasureMapRenderer();
        MinecraftForgeClient.registerItemRenderer(ItemTreasureMap.INSTANCE,renderer);
        MinecraftForge.EVENT_BUS.register(renderer);
    }

    @Override public boolean handleRenderType(ItemStack item,ItemRenderType type) {
        return type==ItemRenderType.FIRST_PERSON_MAP;
    }

    @Override public boolean shouldUseRenderHelper(ItemRenderType type,ItemStack stack,ItemRendererHelper helper) {
        return false;
    }

    @Override public void renderItem(ItemRenderType type,ItemStack stack,Object... data) {
        render(stack,(MapData)data[2],false);
    }

    @SubscribeEvent public void frame(RenderItemInFrameEvent event) {
        if (event.item==null || event.item.getItem()!=ItemTreasureMap.INSTANCE) return;
        event.setCanceled(true);
        MapData map=ItemTreasureMap.INSTANCE.getMapData(event.item,event.entityItemFrame.worldObj);
        GL11.glPushMatrix();
        try {
            GL11.glRotatef(180,0,1,0);
            GL11.glRotatef(180,0,0,1);
            GL11.glScalef(1/128F,1/128F,1/128F);
            switch (event.entityItemFrame.getRotation()) {
                case 1: GL11.glTranslatef(-66.5F,-84.5F,-1.5F); break;
                case 2: GL11.glTranslatef(-64,-82,-1.5F); break;
                case 3: GL11.glTranslatef(-61.5F,-84.5F,-1.5F); break;
                default: GL11.glTranslatef(-64,-87,-1.5F);
            }
            render(event.item,map,true);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void render(ItemStack stack,MapData map,boolean frame) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_CURRENT_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER,.01F);
            GL11.glColor4f(1,1,1,1);
            quad(map==null?PAPER:GRID,-7,135,-.005F,false);
            if (map==null) return;
            updateTerrain(map.colors);
            quad(terrainId,0,128,-.01F,false);
            NBTTagCompound tag=stack.getTagCompound();
            if (tag!=null && tag.hasKey("TreasureX") && tag.hasKey("TreasureZ"))
                marker(CROSS,tag.getByte("TreasureX"),tag.getByte("TreasureZ"),8,-.02F);
            if (!frame) for (Object icon:map.playersVisibleOnMap.values()) {
                MapData.MapCoord point=(MapData.MapCoord)icon;
                if (point.iconSize!=0 && point.iconSize!=6 && point.iconSize!=7) continue;
                marker(point.iconSize==0?PLAYER:point.iconSize==6?EDGE:FAR,
                        point.centerX,point.centerZ,point.iconRotation,-.03F);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    // One reusable texture, including for framed maps. Transparent pixels expose the modern grid.
    private void updateTerrain(byte[] colors) {
        if (terrain==null) {
            terrain=new DynamicTexture(128,128);
            terrainId=Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("treasure",terrain);
        } else if (Arrays.equals(previous,colors)) return;
        int[] pixels=terrain.getTextureData();
        for (int i=0;i<previous.length;i++) {
            int value=colors[i]&255;
            MapColor color=MapColor.mapColorArray[value>>2];
            pixels[i]=value<4 || color==null ? 0 : color.func_151643_b(value&3);
        }
        System.arraycopy(colors,0,previous,0,previous.length);
        terrain.updateDynamicTexture();
    }

    private static void marker(ResourceLocation icon,byte x,byte z,int rotation,float depth) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(64+x*.5F,64+z*.5F,depth);
            GL11.glRotatef(rotation*22.5F,0,0,1);
            GL11.glTranslatef(-.5F,.5F,0);
            quad(icon,-4,4,0,true);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static void quad(ResourceLocation texture,float min,float max,float z,boolean flip) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        Tessellator t=Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(min,max,z,0,flip?0:1);
        t.addVertexWithUV(max,max,z,1,flip?0:1);
        t.addVertexWithUV(max,min,z,1,flip?1:0);
        t.addVertexWithUV(min,min,z,0,flip?1:0);
        t.draw();
    }
}
