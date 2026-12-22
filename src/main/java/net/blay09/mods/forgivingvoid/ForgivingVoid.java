package net.blay09.mods.forgivingvoid;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Forgiving Void - 1.8.9 Forge port.
 *
 * Based on the MIT-licensed Forgiving Void by BlayTheNinth (1.10.2 branch),
 * adapted to Minecraft 1.8.9 / Forge 11.15.1.2318 (production SRG names).
 */
@Mod(modid = ForgivingVoid.MOD_ID, name = "Forgiving Void", version = ForgivingVoid.VERSION,
        acceptableRemoteVersions = "*")
public class ForgivingVoid {

    public static final String MOD_ID = "forgivingvoid";
    public static final String VERSION = "1.8.9-1.0.0";
    private static final Logger logger = LogManager.getLogger(MOD_ID);

    // UUID -> remaining ticks before the landing-fall protection expires (safety net).
    private static final Map<UUID, Integer> protectedPlayers = new HashMap<UUID, Integer>();
    private static final int PROTECTION_TIMEOUT_TICKS = 600;

    private static int triggerAtY = -32;
    private static int fallingHeight = 300;
    private static float damageOnFall = 0f;
    private static boolean preventDeath = true;
    private static boolean triggerInOverworld = true;
    private static boolean triggerInNether = true;
    private static boolean triggerInEnd = true;
    private static boolean enableDebugLog = false;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Configuration config = new Configuration(event.getSuggestedConfigurationFile());
        try {
            config.load();
            triggerAtY = config.getInt("triggerAtY", Configuration.CATEGORY_GENERAL, -32, -128, 0,
                    "Y level at which the player is rescued from the void (default -32, before vanilla void damage).");
            fallingHeight = config.getInt("fallingHeight", Configuration.CATEGORY_GENERAL, 300, 256, 1024,
                    "Height from which the player falls back down after a void rescue (clamped below the Nether bedrock ceiling in the Nether).");
            damageOnFall = config.getFloat("damageOnFall", Configuration.CATEGORY_GENERAL, 0f, 0f, 20f,
                    "Fall damage applied on landing after a void rescue. 0 = completely safe (default).");
            preventDeath = config.getBoolean("preventDeath", Configuration.CATEGORY_GENERAL, true,
                    "If damageOnFall > 0, never let the rescue landing kill the player.");
            triggerInOverworld = config.getBoolean("triggerInOverworld", Configuration.CATEGORY_GENERAL, true,
                    "Enable void rescue in the Overworld (dimension 0).");
            triggerInNether = config.getBoolean("triggerInNether", Configuration.CATEGORY_GENERAL, true,
                    "Enable void rescue in the Nether (dimension -1).");
            triggerInEnd = config.getBoolean("triggerInEnd", Configuration.CATEGORY_GENERAL, true,
                    "Enable void rescue in the End (dimension 1).");
            enableDebugLog = config.getBoolean("enableDebugLog", Configuration.CATEGORY_GENERAL, false,
                    "Log each void rescue to the console.");
        } finally {
            if (config.hasChanged()) {
                config.save();
            }
        }
        logger.info("Forgiving Void 1.8.9 loaded: triggerAtY={}, fallingHeight={}, damageOnFall={}",
                triggerAtY, fallingHeight, damageOnFall);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.side != Side.SERVER || event.phase != TickEvent.Phase.START) {
            return;
        }
        expireProtection();

        EntityPlayer player = event.player;
        if (!(player instanceof EntityPlayerMP)) {
            return;
        }
        // field_70163_u = posY, field_71093_bK = dimension
        if (player.field_70163_u < triggerAtY && isEnabledForDimension(player.field_71093_bK)) {
            rescuePlayer((EntityPlayerMP) player);
        }
    }

    private static void expireProtection() {
        if (protectedPlayers.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = protectedPlayers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            int remaining = entry.getValue() - 1;
            if (remaining <= 0) {
                it.remove();
            } else {
                entry.setValue(remaining);
            }
        }
    }

    private void rescuePlayer(EntityPlayerMP player) {
        // field_70154_o = ridingEntity, func_70078_a = mountEntity
        if (player.field_70154_o != null) {
            player.func_70078_a(null);
        }
        // field_70153_n = riddenByEntity
        Entity rider = player.field_70153_n;
        if (rider != null) {
            rider.field_70154_o = null;
        }

        protectedPlayers.put(player.func_110124_au(), PROTECTION_TIMEOUT_TICKS);

        // Reset previous falling motion and fall distance so the rescue fall starts clean.
        player.field_70159_w = 0.0D; // motionX
        player.field_70181_x = 0.0D; // motionY
        player.field_70179_y = 0.0D; // motionZ
        player.field_70143_R = 0.0F; // fallDistance

        // The Nether has a bedrock ceiling at Y=127; stay below it to avoid trapping the player above it.
        int targetY = player.field_71093_bK == -1 ? Math.min(fallingHeight, 120) : fallingHeight;

        // func_70634_a = setPositionAndUpdate (also resyncs server-side managed pos and sends S08 to client)
        player.func_70634_a(player.field_70165_t, (double) targetY, player.field_70161_v);
        player.field_70159_w = 0.0D;
        player.field_70181_x = 0.0D;
        player.field_70179_y = 0.0D;
        player.field_70143_R = 0.0F;

        if (enableDebugLog) {
            logger.info("Void rescue: {} (dim {}, x={}, z={}) -> y={}",
                    player.func_70005_c_(), player.field_71093_bK,
                    player.field_70165_t, player.field_70161_v, targetY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerFall(LivingFallEvent event) {
        if (!(event.entityLiving instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.entityLiving;
        if (protectedPlayers.remove(player.func_110124_au()) == null) {
            return;
        }

        // In 1.8.9 LivingFallEvent is not cancelable; zeroing distance/damageMultiplier nullifies the damage.
        event.distance = 0f;
        event.damageMultiplier = 0f;

        if (damageOnFall > 0f) {
            float damage = damageOnFall;
            if (preventDeath && player.func_110143_aJ() - damage <= 0f) {
                damage = player.func_110143_aJ() - 0.5f;
            }
            if (damage > 0f) {
                // field_76379_h = DamageSource.fall, func_70097_a = attackEntityFrom
                player.func_70097_a(DamageSource.field_76379_h, damage);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        protectedPlayers.remove(event.player.func_110124_au());
    }

    private static boolean isEnabledForDimension(int dimension) {
        if (dimension == 0) {
            return triggerInOverworld;
        } else if (dimension == -1) {
            return triggerInNether;
        } else if (dimension == 1) {
            return triggerInEnd;
        }
        return false;
    }
}
