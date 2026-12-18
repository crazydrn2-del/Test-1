package ua.rpkingdom.guild;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

final class Commands implements CommandExecutor, TabCompleter {
    private final GuildPlugin pl;
    private final Guild g;

    Commands(GuildPlugin pl) {
        this.pl = pl;
        this.g = pl.guild;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        switch (c.getName().toLowerCase()) {
            case "guildboard": return board(s, a);
            case "gadmin": return admin(s, a);
            case "guildnpc": return npc(s, a);
            case "guildyes":
                if (s instanceof Player p) g.acceptInvite(p);
                return true;
            case "guildno":
                if (s instanceof Player p) g.declineInvite(p);
                return true;
            default: return false;
        }
    }

    private boolean board(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) {
            s.sendMessage("Лише для гравців.");
            return true;
        }
        if (a.length == 0) {
            Msg.say(p, "&e/guildboard set &7- зробити блок дошкою, &e/guildboard remove &7- прибрати, &e/guildboard cancel &7- відмінити, &e/guildboard open &7- відкрити меню");
            return true;
        }
        UUID u = p.getUniqueId();
        switch (a[0].toLowerCase()) {
            case "set":
                pl.adminMode.put(u, "board_set");
                Msg.say(p, "Тепер клікни ПКМ по блоку, який стане дошкою (це блок за моделькою, у який потрапляє клік).");
                break;
            case "remove":
                pl.adminMode.put(u, "board_remove");
                Msg.say(p, "Тепер клікни ПКМ по блоку дошки, щоб прибрати її.");
                break;
            case "cancel":
                pl.adminMode.remove(u);
                Msg.say(p, "&7Відмінено.");
                break;
            case "open":
                pl.menus.openBoard(p, g.rankOf(u));
                break;
            default:
                Msg.say(p, "&e/guildboard set|remove|cancel|open");
                break;
        }
        return true;
    }

    private boolean npc(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) return true;
        if (!g.nearNpc(p)) {
            Msg.say(p, "&7Підійди ближче до " + g.npcName() + ".");
            return true;
        }
        if (a.length == 0) pl.dialog.start(p);
        else pl.dialog.action(p, a[0].toLowerCase());
        return true;
    }

    private boolean admin(CommandSender s, String[] a) {
        if (a.length == 0) {
            s.sendMessage("§e[Гільдія] npc | rotate | check | fix | clear <нік> | reset <нік> | setxp <нік> <XP> | reload");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "npc":
                if (s instanceof Player p) {
                    pl.adminMode.put(p.getUniqueId(), "npc");
                    Msg.say(p, "Тепер клікни ПКМ по істоті або NPC (Citizens), яка буде трактирником. Повторний клік знімає прив'язку.");
                }
                break;
            case "rotate":
                g.rotate(true);
                s.sendMessage("§a[Гільдія] Щоденні квести оновлено.");
                break;
            case "check":
                int bad = g.checkQuests(s);
                s.sendMessage("§a[Гільдія] Перевірено §e" + g.quests.size() + " §aквестів, помилок: §e" + bad);
                break;
            case "fix":
                if (s instanceof Player p) {
                    g.checkRank(p, false);
                    s.sendMessage("§a[Гільдія] Ранг оновлено.");
                }
                break;
            case "reload":
                pl.reloadConfig();
                g.loadQuests();
                g.rotate(true);
                s.sendMessage("§a[Гільдія] Налаштування й квести перезавантажено.");
                break;
            case "clear":
            case "reset":
            case "setxp":
                return playerCmd(s, a);
            default:
                s.sendMessage("§e[Гільдія] npc | rotate | check | fix | clear <нік> | reset <нік> | setxp <нік> <XP> | reload");
        }
        return true;
    }

    private boolean playerCmd(CommandSender s, String[] a) {
        if (a.length < 2) {
            s.sendMessage("§c/gadmin " + a[0] + " <нік>" + (a[0].equals("setxp") ? " <XP>" : ""));
            return true;
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer t = Bukkit.getOfflinePlayer(a[1]);
        UUID u = t.getUniqueId();
        PlayerData d = g.pd(u);
        switch (a[0].toLowerCase()) {
            case "clear":
                wipe(u);
                s.sendMessage("§a[Гільдія] Квести гравця очищено.");
                break;
            case "reset":
                wipe(u);
                d.xp = 0;
                d.total = 0;
                d.lastRank = 1;
                d.done.clear();
                s.sendMessage("§a[Гільдія] Гравця скинуто повністю: ранг F, 0 XP, квести очищено.");
                break;
            default:
                if (a.length < 3) {
                    s.sendMessage("§c/gadmin setxp <нік> <XP>");
                    return true;
                }
                try {
                    d.xp = Math.max(0, Integer.parseInt(a[2]));
                } catch (NumberFormatException ex) {
                    s.sendMessage("§cXP має бути числом.");
                    return true;
                }
                d.lastRank = Ranks.idx(d.xp);
                s.sendMessage("§a[Гільдія] Досвід встановлено: " + d.xp + " XP.");
                break;
        }
        g.save();
        return true;
    }

    private void wipe(UUID u) {
        PlayerData d = g.pd(u);
        Player online = Bukkit.getPlayer(u);
        for (String id : new ArrayList<>(d.active.keySet())) {
            if (online != null) g.removePaper(online, id);
            g.cleanQuest(u, id, null);
        }
        g.invites.remove(u);
        g.groupLeader.remove(u);
        g.groupQuest.remove(u);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> out = new ArrayList<>();
        String n = c.getName().toLowerCase();
        if (a.length == 1) {
            if (n.equals("guildboard")) out.addAll(List.of("set", "remove", "cancel", "open"));
            if (n.equals("gadmin")) out.addAll(List.of("npc", "rotate", "check", "fix", "clear", "reset", "setxp", "reload"));
        } else if (a.length == 2 && n.equals("gadmin") && List.of("clear", "reset", "setxp").contains(a[0].toLowerCase())) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        }
        String pre = a.length == 0 ? "" : a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(pre));
        return out;
    }
}
