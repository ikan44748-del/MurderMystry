package my.voidmm;

import my.voidmm.command.MMCommand;
import my.voidmm.game.GameManager;
import my.voidmm.gui.Menus;
import my.voidmm.listener.GameListener;
import my.voidmm.map.MapManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class VoidMurderMystery extends JavaPlugin {
    private GameManager game;
    private MapManager maps;
    private Menus menus;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        maps = new MapManager(this);
        game = new GameManager(this);
        menus = new Menus(this);
        Bukkit.getPluginManager().registerEvents(new GameListener(this), this);
        getCommand("mm").setExecutor(new MMCommand(this));
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
    }

    public GameManager game() { return game; }
    public MapManager maps() { return maps; }
    public Menus menus() { return menus; }
}
