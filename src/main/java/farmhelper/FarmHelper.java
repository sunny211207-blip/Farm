package farmhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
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

@Mod(modid = "farmhelper", name = "Farm Helper", version = "1.0.3", clientSideOnly = true)
public class FarmHelper {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final KeyBinding lockKey = new KeyBinding("Mouse Lock", Keyboard.KEY_L, "Farm Helper");
    private final KeyBinding hudKey = new KeyBinding("Toggle HUD", Keyboard.KEY_H, "Farm Helper");

    private Configuration config;
    private boolean locked = false, hud = true;
    private float oldSensitivity = 0.5F;
    private int hudX = 5, hudY = 5;
    private String angleText = "", speedText = "";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        config.load();
        hudX = config.get("hud", "x", 5).getInt();
        hudY = config.get("hud", "y", 5).getInt();
        hud = config.get("hud", "enabled", true).getBoolean();

        ClientRegistry.registerKeyBinding(lockKey);
        ClientRegistry.registerKeyBinding(hudKey);
        ClientCommandHandler.instance.registerCommand(new FhCommand());
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void say(String text) {
        if (mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText("\u00a7a[FarmHelper] \u00a7f" + text));
        }
    }

    // Sensitivity -1/3 means the camera does not move at all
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
            config.get("hud", "enabled", true).set(hud);
            config.save();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        setLock(false);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || mc.thePlayer == null) return;

        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        float yaw = MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw);

        angleText = String.format("\u00a7eYaw: \u00a7f%.2f  \u00a7ePitch: \u00a7f%.2f",
                yaw, mc.thePlayer.rotationPitch);
        speedText = String.format("\u00a7eSpeed: \u00a7f%.2f blocks/s", Math.sqrt(dx * dx + dz * dz) * 20);
    }

    @SubscribeEvent
    public void onRender(RenderGameOverlayEvent.Text event) {
        if (!hud || mc.thePlayer == null || mc.gameSettings.showDebugInfo) return;

        mc.fontRendererObj.drawStringWithShadow(angleText, hudX, hudY, 0xFFFFFF);
        mc.fontRendererObj.drawStringWithShadow(speedText, hudX, hudY + 10, 0xFFFFFF);
        if (locked) {
            mc.fontRendererObj.drawStringWithShadow("\u00a7c\u00a7lMOUSE LOCKED", hudX, hudY + 20, 0xFFFFFF);
        }
    }

    private class FhCommand extends CommandBase {
        @Override
        public String getCommandName() {
            return "fh";
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/fh pos <x> <y>";
        }

        @Override
        public boolean canCommandSenderUseCommand(ICommandSender sender) {
            return true;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            if (args.length != 3 || !args[0].equalsIgnoreCase("pos")) {
                say(getCommandUsage(sender));
                return;
            }
            try {
                int newX = Integer.parseInt(args[1]);
                int newY = Integer.parseInt(args[2]);
                hudX = newX;
                hudY = newY;
                config.get("hud", "x", 5).set(hudX);
                config.get("hud", "y", 5).set(hudY);
                config.save();
                say("HUD move ho gaya");
            } catch (NumberFormatException e) {
                say("Number sahi likho. " + getCommandUsage(sender));
            }
        }
    }
}
