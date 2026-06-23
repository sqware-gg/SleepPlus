package dev.sleepplus.sleep;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlayerPreferenceStore {
    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, String> names = new HashMap<>();
    private final Set<UUID> ignored = new HashSet<>();

    public PlayerPreferenceStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "preferences.yml");
        reload();
    }

    public synchronized void reload() {
        names.clear();
        ignored.clear();

        YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = configuration.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String name = players.getString(key + ".name", "");
                boolean value = players.getBoolean(key + ".ignored", false);
                if (name != null && !name.isBlank()) {
                    names.put(uuid, name);
                }
                if (value) {
                    ignored.add(uuid);
                }
            } catch (IllegalArgumentException ignoredException) {
                plugin.getLogger().warning("Ignoring invalid UUID in preferences.yml: " + key);
            }
        }
    }

    public synchronized void save() {
        YamlConfiguration configuration = new YamlConfiguration();
        for (UUID uuid : ignored) {
            String path = "players." + uuid;
            configuration.set(path + ".name", names.getOrDefault(uuid, ""));
            configuration.set(path + ".ignored", true);
        }

        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                plugin.getLogger().warning("Could not create data folder for preferences.yml.");
            }
            configuration.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save preferences.yml: " + e.getMessage());
        }
    }

    public synchronized boolean isIgnored(UUID uuid) {
        return ignored.contains(uuid);
    }

    public synchronized void setIgnored(Player player, boolean value) {
        names.put(player.getUniqueId(), player.getName());
        if (value) {
            ignored.add(player.getUniqueId());
        } else {
            ignored.remove(player.getUniqueId());
        }
        save();
    }
}
