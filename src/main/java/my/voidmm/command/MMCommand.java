package my.voidmm.command;

import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class MMCommand implements CommandExecutor {
    private final VoidMurderMystery plugin;

    public MMCommand(VoidMurderMystery plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Arahan ini untuk pemain sahaja.");
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        var game = plugin.game();
        if (sub.equals("join")) {
            if (game.running()) Msg.send(p, "&cPerlawanan sedang berlangsung.");
            else if (game.queue.size() >= 16) Msg.send(p, "&cBarisan penuh (16).");
            else { game.queue.add(p.getUniqueId()); Msg.send(p, "&dAnda menyertai barisan. &7(" + game.queue.size() + "/16)"); }
            return true;
        }
        if (sub.equals("leave")) {
            if (game.data(p) != null) game.quit(p); else game.queue.remove(p.getUniqueId());
            Msg.send(p, "&7Anda telah keluar.");
            return true;
        }
        if (!p.hasPermission("voidmm.admin")) {
            Msg.send(p, "&7Guna &d/mm join &7atau &d/mm leave");
            return true;
        }
        switch (sub) {
            case "admin" -> plugin.menus().admin(p);
            case "start" -> game.start(p);
            case "stop" -> game.end("&c&lTAMAT", "&7Dihentikan oleh pentadbir.");
            case "buildmap" -> plugin.maps().build(p);
            case "undomap" -> plugin.maps().undo(p);
            case "setlobby" -> { plugin.maps().setLobby(p.getLocation()); Msg.send(p, "&aLobi disimpan."); }
            case "dummy" -> {
                if (game.running() && game.testMode()) game.combat.spawnDummy(p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(4)));
                else Msg.send(p, "&cHanya semasa perlawanan dalam Mod Ujian.");
            }
            default -> Msg.send(p, "&7/mm <join|leave|admin|start|stop|buildmap|undomap|setlobby|dummy>");
        }
        return true;
    }
}
