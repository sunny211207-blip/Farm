package farmhelper;

import net.minecraft.block.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "farmhelper", name = "Farm Helper", version = "1.0", clientSideOnly = true)
public class FarmHelper {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final KeyBinding lockKey = new KeyBinding("Mouse Lock", Keyboard.KEY_L, "Farm Helper");
    private final KeyBinding hudKey = new KeyBinding("Toggle HUD", Keyboard.KEY_H, "Farm Helper");

    private Configuration config;
    private boolean hud = true, locked = false, hasTarget = false;
    private float targetYaw, targetPitch, oldSensitivity = 0.5F;
    private int hudX = 5, hudY = 5;

    private BlockPos lastCrop;
    private int crops = 0, activeTicks = 0, idleTicks = 100;
    private double speed = 0;
    private final java.util.List<String> lines = new java.util.ArrayList<String>();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        hud = config.get("hud", "enabled", true).getBoolean();
        hudX = config.get("hud", "x", 5).getInt();
        hudY = config.get("hud", "y", 5).getInt();
        hasTarget = config.get("target", "set", false).getBoolean();
        targetYaw = (float) config.get("target", "yaw", 0.0).getDouble();
        targetPitch = (float) config.get("target", "pitch", 0.0).getDouble();

        ClientRegistry.registerKeyBinding(lockKey);
        ClientRegistry.registerKeyBinding(hudKey);
        ClientCommandHandler.instance.registerCommand(new FhCommand());
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void save() {
        config.get("hud", "enabled", true).set(hud);
        config.get("hud", "x", 5).set(hudX);
        config.get("hud", "y", 5).set(hudY);
        config.get("target", "set", false).set(hasTarget);
        config.get("target", "yaw", 0.0).set(targetYaw);
        config.get("target", "pitch", 0.0).set(targetPitch);
        config.save();
    }

    private void say(String text) {
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("\u00a7a[FarmHelper] \u00a7f" + text));
        }
    }

    // Mouse lock: sensitivity -1/3 means the camera does not move at all.
    private void setLock(boolean value) {
        if (value == locked) return;
        locked = value;
        if (locked) {
            oldSensitivity = mc.gameSettings.mouseSensitivity;
            mc.gameSettings.mouseSensitivity = -1F / 3F;
        } else {
            mc.gameSettings.mouseSensitivity = oldSensitivity;
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (lockKey.isPressed()) {
            setLock(!locked);
            say(locked ? "Mouse LOCKED" : "Mouse unlocked");
        }
        if (hudKey.isPressed()) {
            hud = !hud;
            save();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        setLock(false);
        lastCrop = null;
    }

    private boolean isCrop(Block b) {
        return b instanceof BlockCrops || b instanceof BlockNetherWart || b instanceof BlockReed
                || b instanceof BlockCactus || b instanceof BlockMelon || b instanceof BlockPumpkin
                || b instanceof BlockCocoa || b instanceof BlockMushroom;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mc.thePlayer == null || mc.theWorld == null) return;

        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        speed = Math.sqrt(dx * dx + dz * dz) * 20;

        // A crop we were hitting is now air = one crop broken
        if (lastCrop != null && mc.theWorld.isAirBlock(lastCrop)) {
            crops++;
            idleTicks = 0;
            lastCrop = null;
        }

        MovingObjectPosition hit = mc.objectMouseOver;
        if (mc.gameSettings.keyBindAttack.isKeyDown() && hit != null
                && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                && isCrop(mc.theWorld.getBlockState(hit.getBlockPos()).getBlock())) {
            lastCrop = hit.getBlockPos();
        }

        // Timer pauses after 3 seconds without breaking a crop
        if (idleTicks < 60) {
            idleTicks++;
            activeTicks++;
        }

        lines.clear();
        if (hud) buildLines();
    }

    // Called 20 times a second, so strings are not rebuilt on every frame
    private void buildLines() {
        float yaw = MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw);
        float pitch = mc.thePlayer.rotationPitch;
        lines.add(String.format("\u00a7eYaw: \u00a7f%.2f  \u00a7ePitch: \u00a7f%.2f", yaw, pitch));

        if (hasTarget) {
            float dYaw = MathHelper.wrapAngleTo180_float(targetYaw - yaw);
            float dPitch = targetPitch - pitch;
            boolean ok = Math.abs(dYaw) < 0.3F && Math.abs(dPitch) < 0.3F;
            lines.add((ok ? "\u00a7aAngle OK " : "\u00a7cAngle galat ")
                    + String.format("(move yaw %+.2f, pitch %+.2f)", dYaw, dPitch));
        }

        lines.add(String.format("\u00a7eXYZ: \u00a7f%.1f / %.1f / %.1f",
                mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ));
        lines.add(String.format("\u00a7eSpeed: \u00a7f%.2f blocks/s", speed));

        double seconds = activeTicks / 20.0;
        double perSecond = seconds > 0 ? crops / seconds : 0;
        lines.add(String.format("\u00a7eCrops: \u00a7f%d  (%.1f/s)", crops, perSecond));

        int s = (int) seconds;
        lines.add(String.format("\u00a7eFarm time: \u00a7f%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));

        if (locked) lines.add("\u00a7c\u00a7lMOUSE LOCKED");
    }

    @SubscribeEvent
    public void onRender(RenderGameOverlayEvent.Text event) {
        if (!hud || mc.thePlayer == null || mc.gameSettings.showDebugInfo) return;

        int y = hudY;
        for (int i = 0; i < lines.size(); i++) {
            mc.fontRendererObj.drawStringWithShadow(lines.get(i), hudX, y, 0xFFFFFF);
            y += 10;
        }
    }

    private class FhCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "fh";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/fh set [yaw pitch] | clear | pos <x> <y> | reset";
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return true;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            try {
                if (args.length == 1 && args[0].equalsIgnoreCase("set")) {
                    targetYaw = MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw);
                    targetPitch = mc.thePlayer.rotationPitch;
                    hasTarget = true;
                    say("Current angle save ho gaya");
                } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
                    float newYaw = Float.parseFloat(args[1]);
                    float newPitch = Float.parseFloat(args[2]);
                    targetYaw = newYaw;
                    targetPitch = newPitch;
                    hasTarget = true;
                    say("Target angle set");
                } else if (args.length == 1 && args[0].equalsIgnoreCase("clear")) {
                    hasTarget = false;
                    say("Target angle hata diya");
                } else if (args.length == 3 && args[0].equalsIgnoreCase("pos")) {
                    int newX = Integer.parseInt(args[1]);
                    int newY = Integer.parseInt(args[2]);
                    hudX = newX;
                    hudY = newY;
                    say("HUD move ho gaya");
                } else if (args.length == 1 && args[0].equalsIgnoreCase("reset")) {
                    crops = 0;
                    activeTicks = 0;
                    say("Counter reset");
                } else {
                    say(getCommandUsage(sender));
                    return;
                }
                save();
            } catch (NumberFormatException e) {
                say("Number sahi likho. " + getCommandUsage(sender));
            }
        }
    }
}
