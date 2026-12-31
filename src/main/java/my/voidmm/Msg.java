package my.voidmm;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class Msg {
    public static final String PREFIX = "&5&l[Void] &r";

    public static String c(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    public static Component comp(String s) { return LegacyComponentSerializer.legacySection().deserialize(c(s)); }
    public static void send(CommandSender to, String s) { to.sendMessage(c(PREFIX + s)); }
    public static void bar(Player p, String s) { p.sendActionBar(comp(s)); }
    public static void title(Player p, String title, String sub) { p.sendTitle(c(title), c(sub), 10, 60, 15); }
}
