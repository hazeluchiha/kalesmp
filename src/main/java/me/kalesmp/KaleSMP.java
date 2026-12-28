package me.kalesmp;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;

public class KaleSMP extends JavaPlugin implements Listener {
    private int remaining;
    private Scoreboard board;
    private Objective sidebar;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        remaining = getConfig().getInt("remaining-seconds");

        board = Bukkit.getScoreboardManager().getNewScoreboard();
        sidebar = board.registerNewObjective("kale", Criteria.DUMMY,
                Component.text("KALE SMP", NamedTextColor.GREEN, TextDecoration.BOLD));
        sidebar.setDisplaySlot(DisplaySlot.SIDEBAR);
        sidebar.numberFormat(NumberFormat.blank());

        getServer().getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 0L, 20L);
    }

    @Override
    public void onDisable() {
        save();
    }

    private void save() {
        getConfig().set("remaining-seconds", remaining);
        saveConfig();
    }

    private void tick() {
        if (remaining > 0 && --remaining == 0) {
            Bukkit.broadcast(Component.text("Grace period is over! PvP is on.", NamedTextColor.RED));
            save();
        }
        update();
    }

    private void update() {
        line("space", 4, Component.empty());
        line("label", 3, Component.text("Grace Period", NamedTextColor.YELLOW));
        line("time", 2, remaining > 0
                ? Component.text(format(remaining), NamedTextColor.WHITE)
                : Component.text("Ended", NamedTextColor.RED));
        line("online", 1, Component.text("Players: " + Bukkit.getOnlinePlayers().size(), NamedTextColor.GRAY));

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getScoreboard() != board) p.setScoreboard(board);
            p.sendPlayerListHeaderAndFooter(
                    Component.text("KALE SMP", NamedTextColor.GREEN, TextDecoration.BOLD),
                    Component.text("Online: " + Bukkit.getOnlinePlayers().size()
                            + "  |  Ping: " + p.getPing() + "ms", NamedTextColor.GRAY));
        }
    }

    private void line(String id, int order, Component text) {
        Score score = sidebar.getScore(id);
        score.setScore(order);
        score.customName(text);
    }

    private static String format(int s) {
        return String.format("%02d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60);
    }

    // Accepts 30s, 10m, 2h; a plain number means minutes
    private static int parse(String in) {
        String s = in.toLowerCase();
        if (!s.matches("\\d{1,5}[smh]?")) return -1;
        char unit = s.charAt(s.length() - 1);
        int n = Integer.parseInt(s.replaceAll("[smh]", ""));
        int secs = unit == 's' ? n : unit == 'h' ? n * 3600 : n * 60;
        return secs > 0 && secs <= 604800 ? secs : -1;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kalesmp.admin")) {
            sender.sendMessage(Component.text("You don't have permission.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            int secs = parse(args[1]);
            if (secs < 0) return false;
            remaining = secs;
            Bukkit.broadcast(Component.text("Grace period started: " + format(secs), NamedTextColor.GREEN));
        } else if (args.length == 1 && args[0].equalsIgnoreCase("stop")) {
            remaining = 0;
            Bukkit.broadcast(Component.text("Grace period stopped. PvP is on.", NamedTextColor.RED));
        } else {
            return false;
        }
        save();
        update();
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        update();
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (remaining <= 0 || !(e.getEntity() instanceof Player victim)) return;
        Object source = e.getDamager();
        if (source instanceof Projectile pr) source = pr.getShooter();
        else if (source instanceof Tameable pet) source = pet.getOwner();
        else if (source instanceof TNTPrimed tnt) source = tnt.getSource();
        else if (source instanceof AreaEffectCloud cloud) source = cloud.getSource();

        if (source instanceof Player attacker && !attacker.equals(victim)) {
            e.setCancelled(true);
            attacker.sendActionBar(Component.text("PvP is off during grace period!", NamedTextColor.RED));
        }
    }
}
