package ua.rpkingdom.guild;

import java.util.ArrayList;
import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Розмова з трактирником у чаті. */
final class Dialog {
    private final GuildPlugin pl;
    private final Guild g;

    Dialog(GuildPlugin pl) {
        this.pl = pl;
        this.g = pl.guild;
    }

    void say(Player p, String m) {
        p.sendMessage(Msg.chat("&e[" + g.npcName() + "] &f" + m));
    }

    private void buttons(Player p, String kind, String quest) {
        Step st = new Step();
        st.step = kind;
        st.quest = quest;
        g.steps.put(p.getUniqueId(), st);
        switch (kind) {
            case "menu0":
                Msg.buttons(p,
                        Msg.button("Взяти завдання", NamedTextColor.GREEN, "/guildnpc take", "Взяти завдання"),
                        Msg.button("Скасувати виконання", NamedTextColor.RED, "/guildnpc cancel", "Скасувати завдання"),
                        Msg.button("Піти", NamedTextColor.GRAY, "/guildnpc leave", "Піти"));
                break;
            case "menu1":
                Msg.buttons(p,
                        Msg.button("Скасувати виконання", NamedTextColor.RED, "/guildnpc cancel", "Скасувати завдання"),
                        Msg.button("Піти", NamedTextColor.GRAY, "/guildnpc leave", "Піти"));
                break;
            case "nopeople":
                Msg.buttons(p,
                        Msg.button("Взяти як соло", NamedTextColor.GREEN, "/guildnpc solo", "Іти самому"),
                        Msg.button("Скасувати виконання", NamedTextColor.RED, "/guildnpc cancel", "Скасувати завдання"),
                        Msg.button("Піти", NamedTextColor.GRAY, "/guildnpc leave", "Піти"));
                break;
            case "ctake":
                Msg.buttons(p,
                        Msg.button("Так", NamedTextColor.GREEN, "/guildnpc take_yes", "Беру"),
                        Msg.button("Ні", NamedTextColor.RED, "/guildnpc take_no", "Назад"));
                break;
            case "ccancel":
                Msg.buttons(p,
                        Msg.button("Так", NamedTextColor.GREEN, "/guildnpc cancel_yes", "Скасувати"),
                        Msg.button("Ні", NamedTextColor.RED, "/guildnpc cancel_no", "Назад"));
                break;
            default:
                break;
        }
    }

    /** Гравець клікнув по трактирнику. */
    void start(Player p) {
        UUID u = p.getUniqueId();
        ItemStack hand = p.getInventory().getItemInMainHand();
        String qid = g.paperQuest(hand);
        if (qid == null) {
            int given = 0;
            for (ActiveQuest a : new ArrayList<>(g.pd(u).active.values())) {
                if (a.status < 2 && !g.hasPaper(p, a.id)) {
                    g.givePaper(p, a);
                    given++;
                }
            }
            if (given > 0) say(p, "Загубив папірець? Тримай.");
            else say(p, "Ну? Завдання на дошці висять. Є папірець - тримай у руці й клікай по мені.");
            return;
        }
        ActiveQuest a = g.pd(u).active.get(qid);
        if (a == null || !g.isQuestPaper(hand, qid, u)) {
            say(p, "Цей папірець не твій, або вже недійсний.");
            return;
        }
        Quest q = g.quests.get(qid);
        String name = q == null ? qid : q.name;
        if (a.status == 0) {
            say(p, "«" + name + "», значить. Береш?");
            buttons(p, "menu0", qid);
        } else if (a.status == 1) {
            say(p, "Ти вже на цьому завданні. Що робимо?");
            buttons(p, "menu1", qid);
        } else {
            say(p, "Та ти ж усе зробив. Іди до дошки по нагороду.");
        }
    }

    /** Кнопка в чаті. */
    void action(Player p, String act) {
        UUID u = p.getUniqueId();
        Step st = g.steps.get(u);
        if (st == null) {
            Msg.say(p, "&7Розмова скінчилась. Клікни по " + g.npcName() + " з папірцем ще раз.");
            return;
        }
        if (System.currentTimeMillis() - st.at > 30000) {
            g.steps.remove(u);
            Msg.say(p, "&7Час вийшов. Клікни по " + g.npcName() + " з папірцем ще раз.");
            return;
        }
        String qid = st.quest;
        String s = st.step;
        ActiveQuest a = g.pd(u).active.get(qid);
        if (a == null) {
            g.steps.remove(u);
            say(p, "Це завдання вже не діє.");
            return;
        }
        switch (act) {
            case "leave":
                g.steps.remove(u);
                say(p, "Ну, бувай.");
                break;
            case "take":
                if (!s.equals("menu0")) return;
                if (a.group && 1 + a.members.size() < 2) {
                    say(p, "Один ти цього не потягнеш. Завдання групове, треба хоч двох. Дочекайся, поки приймуть запрошення.");
                    buttons(p, "nopeople", qid);
                    return;
                }
                say(p, "Точно береш?");
                buttons(p, "ctake", qid);
                break;
            case "solo":
                if (!s.equals("nopeople")) return;
                g.toSolo(p, qid);
                say(p, "Сам, то сам. Точно береш?");
                buttons(p, "ctake", qid);
                break;
            case "take_yes":
                if (!s.equals("ctake")) return;
                g.activate(p, qid);
                g.steps.remove(u);
                say(p, "Удачі у виконанні.");
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                break;
            case "take_no":
                if (!s.equals("ctake")) return;
                say(p, "То що робимо?");
                buttons(p, "menu0", qid);
                break;
            case "cancel":
                if (s.equals("menu0") || s.equals("menu1") || s.equals("nopeople")) {
                    say(p, "Точно скасовуєш?");
                    buttons(p, "ccancel", qid);
                }
                break;
            case "cancel_yes":
                if (!s.equals("ccancel")) return;
                g.cancelQuest(p, qid);
                g.steps.remove(u);
                say(p, "Шкода, але будемо раді бачити вас знову.");
                break;
            case "cancel_no":
                if (!s.equals("ccancel")) return;
                say(p, "То що робимо?");
                buttons(p, a.status == 0 ? "menu0" : "menu1", qid);
                break;
            default:
                break;
        }
    }
}
