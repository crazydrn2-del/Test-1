package ua.rpkingdom.guild;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

final class Events implements Listener {
    private final GuildPlugin pl;
    private final Guild g;

    Events(GuildPlugin pl) {
        this.pl = pl;
        this.g = pl.guild;
    }

    // ---------- дошка ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockClick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Player p = e.getPlayer();
        UUID u = p.getUniqueId();
        String mode = pl.adminMode.get(u);
        String key = Guild.key(b);
        if (mode != null && mode.startsWith("board")) {
            e.setCancelled(true);
            pl.adminMode.remove(u);
            if (mode.equals("board_set")) {
                g.boards.add(key);
                Msg.say(p, "&aБлок " + b.getType() + " тепер дошка квестів. ПКМ по ньому відкриває меню.");
            } else {
                if (g.boards.remove(key)) Msg.say(p, "&aДошку прибрано.");
                else Msg.say(p, "&cЦей блок не був дошкою.");
            }
            g.save();
            return;
        }
        if (!g.boards.contains(key)) return;
        e.setCancelled(true);
        if (pl.debounce(u)) return;
        pl.menus.openBoard(p, g.rankOf(u));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBoardBreak(BlockBreakEvent e) {
        if (g.boards.contains(Guild.key(e.getBlock()))) {
            e.setCancelled(true);
            Msg.say(e.getPlayer(), "&cЦе дошка гільдії. Щоб прибрати її, виконай &e/guildboard remove&c.");
        }
    }

    // ---------- NPC ----------

    @EventHandler(priority = EventPriority.HIGH)
    public void onNpcClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        UUID u = p.getUniqueId();
        Entity en = e.getRightClicked();
        String mode = pl.adminMode.get(u);
        if ("npc".equals(mode)) {
            e.setCancelled(true);
            pl.adminMode.remove(u);
            if (g.npcs.remove(en.getUniqueId())) {
                Msg.say(p, "&aПрив'язку трактирника знято.");
            } else {
                g.npcs.add(en.getUniqueId());
                Msg.say(p, "&aЦю істоту прив'язано як трактирника.");
            }
            g.save();
            return;
        }
        if (!g.isNpc(en)) return;
        e.setCancelled(true);
        if (pl.debounce(u)) return;
        pl.dialog.start(p);
    }

    // ---------- меню ----------

    @EventHandler
    public void onInvClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.H h) {
            pl.menus.click(e, h);
        }
    }

    @EventHandler
    public void onInvDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.H) e.setCancelled(true);
    }

    // ---------- чат: ніки групи ----------

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        if (!g.await.containsKey(p.getUniqueId())) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(pl, () -> {
            Await aw = g.await.get(p.getUniqueId());
            if (aw == null) return;
            if (System.currentTimeMillis() - aw.at > 60000) {
                g.await.remove(p.getUniqueId());
                Msg.say(p, "&7Час вийшов. Обери завдання знову.");
                return;
            }
            String t = text.trim();
            if (t.equalsIgnoreCase("відміна") || t.equalsIgnoreCase("скасувати")) {
                g.await.remove(p.getUniqueId());
                Msg.say(p, "&7Добре, не береш.");
                return;
            }
            g.handleNames(p, aw.quest, t);
        });
    }

    // ---------- прогрес ----------

    @EventHandler(ignoreCancelled = true)
    public void onKill(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (v instanceof Player) return;
        Player k = v.getKiller();
        if (k == null || k.getGameMode() == GameMode.CREATIVE) return;
        g.track(k, "kill", v.getType().name().toLowerCase());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlace(BlockPlaceEvent e) {
        g.placed.add(Guild.key(e.getBlock()));
        if (g.placed.size() > 30000) g.placed.clear();
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        String key = Guild.key(e.getBlock());
        if (g.placed.remove(key)) return;
        g.track(p, "mine", e.getBlock().getType().name().toLowerCase());
    }

    // ---------- бій ----------

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player v) g.markCombat(v.getUniqueId());
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player s) g.markCombat(s.getUniqueId());
        else if (d instanceof Player a) g.markCombat(a.getUniqueId());
    }

    // ---------- вхід і вихід ----------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        g.checkRank(e.getPlayer(), false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        g.steps.remove(u);
        g.await.remove(u);
        pl.adminMode.remove(u);
    }
}
