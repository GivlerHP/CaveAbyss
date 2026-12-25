package ru.givler.caveabyss.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import ru.givler.caveabyss.world.BiomeCaves;
import ru.givler.caveabyss.world.CaveStructures;
import ru.givler.caveabyss.world.MagmaTrenches;
import ru.givler.caveabyss.world.RareCaves;

/** /caveabyss locate &lt;kind&gt;: finds rare caves, cave structures and biome cave themes for testing. */
public final class CommandCaveAbyss extends CommandBase {
    private static final String[] STRUCTURES = {"camp", "lab", "crater", "meteor"};

    @Override public String getCommandName() { return "caveabyss"; }

    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override public String getCommandUsage(ICommandSender sender) {
        return "/caveabyss locate <" + String.join("|", all()) + ">";
    }

    private static List<String> all() {
        List<String> names = new ArrayList<String>(Arrays.asList(RareCaves.KINDS));
        names.addAll(Arrays.asList(STRUCTURES));
        names.addAll(Arrays.asList(BiomeCaves.themeNames()));
        return names;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length != 2 || !args[0].equals("locate") || !all().contains(args[1]))
            throw new WrongUsageException(getCommandUsage(sender));
        World world = sender.getEntityWorld();
        if (world.provider.dimensionId != 0) { reply(sender, "Only in the Overworld."); return; }
        ChunkCoordinates from = sender.getPlayerCoordinates();
        String kind = args[1];
        int[] found;
        String note;
        if (kind.equals("crater") || kind.equals("meteor")) {
            found = MagmaTrenches.locateCrater(world.getWorldChunkManager(), world.getSeed(), from.posX, from.posZ, 24);
            note = found == null ? "" : " (predicted crater, radius " + found[3]
                    + ", surface /tp " + found[0] + " 75 " + found[2] + ")";
        } else if (kind.equals("camp") || kind.equals("lab")) {
            found = CaveStructures.locateChunk(world, kind, from.posX, from.posZ, 64);
            note = " (chunk rolled it; built only where a cave floor fits, Y -56..-6)";
        } else if (Arrays.asList(RareCaves.KINDS).contains(kind)) {
            found = RareCaves.locate(world, kind, from.posX, from.posZ, 24);
            note = "";
        } else {
            found = BiomeCaves.locate(world, kind, from.posX, from.posZ, 48);
            note = found == null ? "" : " (" + kind + " pocket, radius " + found[4]
                    + (found[3] == 1 ? ", carves rooms" : ", styles existing caves only")
                    + (found[1] > 0 ? "; above Y=0 only in newly generated chunks" : "") + ")";
        }
        if (found == null) { reply(sender, "No " + kind + " found nearby."); return; }
        int distance = (int) Math.sqrt(Math.pow(found[0] - from.posX, 2) + Math.pow(found[2] - from.posZ, 2));
        reply(sender, kind + ": " + found[0] + " " + found[1] + " " + found[2] + ", " + distance + " blocks away" + note);
    }

    private static void reply(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText(text));
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "locate");
        if (args.length == 2) return getListOfStringsMatchingLastWord(args, all().toArray(new String[0]));
        return null;
    }
}
