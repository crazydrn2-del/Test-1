package ua.rpkingdom.guild;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class GuildPlugin extends JavaPlugin {
    Guild guild;
    Menus menus;
    Dialog dialog;
    final Map<UUID, String> adminMode = new HashMap<>();
    private final Map<UUID, Long> clicks = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "quests.yml").exists()) saveResource("quests.yml", false);
        guild = new Guild(this);
        guild.loadQuests();
        guild.load();
        guild.rotate(false);
        menus = new Menus(this);
        dialog = new Dialog(this);

        Bukkit.getPluginManager().registerEvents(new Events(this), this);
        Commands cmd = new Commands(this);
        for (String name : new String[] {"guildboard", "gadmin", "guildnpc", "guildyes", "guildno"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(cmd);
                pc.setTabCompleter(cmd);
            }
        }

        // щоденне оновлення
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (guild.rotate(false)) {
                Bukkit.broadcast(Msg.chat(Msg.PREFIX + "На дошці нові завдання."));
                guild.save();
            }
        }, 1200L, 1200L);
        // запрошення в групу
        Bukkit.getScheduler().runTaskTimer(this, guild::tickInvites, 40L, 40L);
        // автозбереження
        Bukkit.getScheduler().runTaskTimer(this, guild::save, 6000L, 6000L);
        getLogger().info("Завантажено квестів: " + guild.quests.size());
    }

    @Override
    public void onDisable() {
        if (guild != null) guild.save();
    }

    /** true, якщо гравець клікнув занадто швидко (захист від подвійного кліку). */
    boolean debounce(UUID u) {
        long now = System.currentTimeMillis();
        Long last = clicks.get(u);
        clicks.put(u, now);
        return last != null && now - last < 300;
    }
}
