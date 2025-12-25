package de.jomlua.utils.modules;

import de.jomlua.core;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

public final class RandomTeleport {

    private final core plugin;
    private final Random random = new Random();

    // schneller als HashSet für Enums
    private static final Set<Material> INVALID_BLOCKS = EnumSet.of(
            Material.LAVA,
            Material.WATER,
            Material.CACTUS,
            Material.FIRE
    );

    public RandomTeleport(core plugin) {
        this.plugin = plugin;
    }

    /**
     * Sucht eine sichere zufällige Location.
     * @return Location oder null, wenn nach X Versuchen nichts gefunden wurde
     */
    public Location searchValidLocation(Player player) {
        final World world = player.getWorld();
        final int maxTries = 200; // gegen Endlosschleifen

        for (int i = 0; i < maxTries; i++) {
            Location loc = randomLocation(world);
            if (loc != null && isLocationValid(loc)) {
                return loc;
            }
        }

        core.plugin.getLogger().warning("RTP: Keine valide Position gefunden nach " + maxTries + " Versuchen in Welt " + world.getName());
        return null;
    }

    private Location randomLocation(World world) {
        FileConfiguration config = plugin.getConfig();
        String worldName = world.getName();

        int radius = 25000; // fallback

        if (config.getBoolean("worldborder.enabled", true)) {
            int configured = config.getInt("worldborder.worlds." + worldName + ".size", -1);

            // size muss sinnvoll > 0 sein
            if (configured > 0) {
                radius = Math.max(1, configured / 2);
            } else {
                core.plugin.getLogger().warning("RTP: worldborder aktiviert, aber size fehlt/ungültig für Welt '" + worldName +
                        "'. Nutze fallback radius=" + radius);
            }
        }

        // +/- Bereich (nicht nur positiv)
        int x = random.nextInt(radius * 2 + 1) - radius;
        int z = random.nextInt(radius * 2 + 1) - radius;

        // Chunk laden, sonst kann highestBlock Mist liefern (sync, ist RTP eh)
        world.getChunkAt(x >> 4, z >> 4);

        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight()) return null;

        // auf den Block über dem Boden stellen
        return new Location(world, x + 0.5, y + 1.0, z + 0.5);
    }

    private boolean isLocationValid(Location location) {
        World world = location.getWorld();
        if (world == null) return false;

        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();

        // clamp: nicht unter/über world range
        if (y <= world.getMinHeight() + 1 || y >= world.getMaxHeight() - 1) return false;

        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        Block ground = world.getBlockAt(x, y - 1, z);

        // Boden muss solide & nicht gefährlich
        if (!ground.getType().isSolid()) return false;
        if (INVALID_BLOCKS.contains(ground.getType())) return false;

        // Platz für Spieler: Füße & Kopf müssen frei sein
        if (feet.getType().isSolid()) return false;
        if (head.getType().isSolid()) return false;

        return true;
    }
}

