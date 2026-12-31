package my.voidmm.game;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.UUID;
import my.voidmm.Msg;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

public final class Hud {
    private final GameManager game;
    private final java.util.Map<UUID, BossBar> bars = new java.util.HashMap<>();

    Hud(GameManager game) { this.game = game; }

    void setup() {
        for (UUID id : game.players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Team hidden = board.registerNewTeam("vmm_hidden");
            hidden.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
            game.players.values().forEach(d -> hidden.addEntry(d.name));
            Objective o = board.registerNewObjective("vmm", Criteria.DUMMY, Msg.comp("&5&lVOID &d&lMYSTERY"));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            o.numberFormat(NumberFormat.blank());
            p.setScoreboard(board);
        }
        update();
    }

    void update() {
        long innocents = game.players.values().stream().filter(d -> d.alive && d.role != Role.MURDERER).count();
        String bow = game.combat.bowDropped() ? "&e&lBusur Terjatuh!"
                : game.players.values().stream().anyMatch(d -> d.alive && d.role == Role.DETECTIVE) ? "&aHidup" : "&7Tiada";
        for (PlayerData d : game.players.values()) {
            Player p = Bukkit.getPlayer(d.id);
            if (p == null) continue;
            Objective o = p.getScoreboard().getObjective("vmm");
            if (o == null) continue;
            String role = game.state() == GameManager.State.GRACE ? "&8???" : d.role.color + d.role.label;
            String[] lines = {
                "&8&m----------------",
                "&7Peranan: " + role + (d.alive ? "" : " &8(Gugur)"),
                "&7Rakyat Hidup: &a" + (game.state() == GameManager.State.GRACE ? "?" : innocents),
                "&7Masa: &f" + String.format("%d:%02d", game.timeLeft() / 60, game.timeLeft() % 60),
                "&7Emas Void: &6" + d.gold + "/10",
                "&7Detektif: " + bow,
                "&8&m---------------- "
            };
            for (int i = 0; i < lines.length; i++) {
                Score s = o.getScore("line" + i);
                s.setScore(lines.length - i);
                s.customName(Msg.comp(lines[i]));
            }
        }
    }

    /** Bow reload shown on the XP bar and a BossBar. */
    void cooldowns() {
        long now = System.currentTimeMillis();
        for (PlayerData d : game.players.values()) {
            Player p = Bukkit.getPlayer(d.id);
            if (p == null) continue;
            long left = d.bowReadyAt - now;
            BossBar bar = bars.get(d.id);
            if (left > 0 && d.alive) {
                double progress = Math.min(1, left / 3500.0);
                if (bar == null) {
                    bar = Bukkit.createBossBar(Msg.c("&6Mengisi semula busur..."), BarColor.YELLOW, BarStyle.SOLID);
                    bar.addPlayer(p);
                    bars.put(d.id, bar);
                }
                bar.setProgress(progress);
                p.setExp((float) Math.min(0.999, 1 - progress));
            } else if (bar != null) {
                bar.removeAll();
                bars.remove(d.id);
                p.setExp(0);
            }
        }
    }

    void clear() {
        bars.values().forEach(BossBar::removeAll);
        bars.clear();
    }
}
