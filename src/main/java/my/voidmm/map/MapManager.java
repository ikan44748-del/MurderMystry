package my.voidmm.map;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import my.voidmm.Msg;
import my.voidmm.VoidMurderMystery;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/** Batched building, rollback snapshot, and arena coordinates stored in config.yml. */
public final class MapManager {
    private static final int PER_TICK = 6000;
    private final VoidMurderMystery plugin;
    private final File undoFile;
    private final Map<String, BlockData> cache = new HashMap<>();
    private final Random random = new Random();
    private boolean busy;

    public MapManager(VoidMurderMystery plugin) {
        this.plugin = plugin;
        this.undoFile = new File(plugin.getDataFolder(), "undo.bin.gz");
    }

    public boolean busy() { return busy; }

    private BlockData data(String s) {
        return cache.computeIfAbsent(s, key -> {
            try {
                return Bukkit.createBlockData(key);
            } catch (IllegalArgumentException ex) {
                // "chain" was renamed to "iron_chain" in newer versions
                if (key.equals("chain")) return Bukkit.createBlockData("iron_chain");
                plugin.getLogger().warning("Blok tidak sah: " + key);
                return Bukkit.createBlockData("air");
            }
        });
    }

    private interface Step { void run(int index); }

    /** Runs step(0..total-1) a batch at a time, then done. */
    private void batched(int total, Step step, BooleanSupplier ok, Runnable done) {
        new BukkitRunnable() {
            int i;
            @Override public void run() {
                try {
                    for (int end = Math.min(total, i + PER_TICK); i < end; i++) step.run(i);
                    if (!ok.getAsBoolean()) { cancel(); busy = false; return; }
                    if (i >= total) { cancel(); done.run(); }
                } catch (RuntimeException ex) {
                    cancel();
                    busy = false;
                    plugin.getLogger().severe("Operasi peta gagal: " + ex);
                    ex.printStackTrace();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private static Location cell(Location origin, int i) {
        int x = i % Blueprint.SIZE, z = i / Blueprint.SIZE % Blueprint.SIZE, y = i / (Blueprint.SIZE * Blueprint.SIZE) + Blueprint.MIN_Y;
        return origin.clone().add(x, y, z);
    }

    // ---------- build ----------
    public void build(Player p) {
        if (busy || plugin.game().running()) { Msg.send(p, "&cSila tunggu / tamatkan perlawanan dahulu."); return; }
        if (undoFile.exists()) { Msg.send(p, "&cPeta sedia ada. Guna &e/mm undomap &cdahulu."); return; }
        World w = p.getWorld();
        Location origin = new Location(w, p.getLocation().getBlockX() - 60, p.getLocation().getBlockY() - 1, p.getLocation().getBlockZ() - 60);
        if (origin.getBlockY() + Blueprint.MIN_Y < w.getMinHeight() || origin.getBlockY() + Blueprint.MAX_Y >= w.getMaxHeight()) {
            Msg.send(p, "&cBerdiri lebih tinggi (contoh: Y=100) sebelum membina.");
            return;
        }
        busy = true;
        Msg.send(p, "&dMerangka Kota Kristal Void...");
        Blueprint bp = new CitadelGenerator().generate();

        // pass 1: record what is there now; refuse to overwrite chests and other tile entities
        BlockData[] before = new BlockData[bp.cells.length];
        boolean[] blocked = {false};
        batched(bp.cells.length, i -> {
            if (bp.cells[i] == null) return;
            Block block = cell(origin, i).getBlock();
            if (!block.getType().isAir() && block.getState(false) instanceof TileState) blocked[0] = true;
            before[i] = block.getBlockData();
        }, () -> {
            if (blocked[0]) Msg.send(p, "&cKawasan ini ada peti atau blok berdata. Pilih kawasan kosong.");
            return !blocked[0];
        }, () -> {
            if (!writeUndo(origin, before)) { busy = false; Msg.send(p, "&cGagal menyimpan data undo."); return; }
            Msg.send(p, "&dMembina...");
            batched(bp.cells.length, i -> {
                if (bp.cells[i] != null) cell(origin, i).getBlock().setBlockData(data(bp.cells[i]), false);
            }, () -> true, () -> finish(p, bp, origin));
        });
    }

    private void finish(Player p, Blueprint bp, Location origin) {
        World w = origin.getWorld();
        bp.decor.forEach(d -> {
            try { d.accept(w, origin); } catch (RuntimeException ex) { plugin.getLogger().warning("Hiasan dilangkau: " + ex); }
        });
        var c = plugin.getConfig();
        c.set("arena.world", w.getName());
        c.set("arena.origin", List.of(origin.getBlockX(), origin.getBlockY(), origin.getBlockZ()));
        c.set("arena.spawns", strings(origin, bp.spawns));
        c.set("arena.gold", strings(origin, bp.gold));
        c.set("arena.drips", strings(origin, bp.drips));
        c.set("arena.secret", strings(origin, List.of(new int[]{60, -3, 11})).get(0));
        plugin.saveConfig();
        busy = false;
        if (p.isOnline()) {
            List<Location> spawns = points("arena.spawns");
            if (!spawns.isEmpty()) p.teleport(spawns.get(0));
            Msg.send(p, "&a&lKota Kristal Void siap! &7" + bp.spawns.size() + " spawn, " + bp.gold.size() + " nod emas.");
        }
    }

    private static List<String> strings(Location o, List<int[]> list) {
        return list.stream().map(a -> (o.getBlockX() + a[0]) + "," + (o.getBlockY() + a[1]) + "," + (o.getBlockZ() + a[2])).toList();
    }

    // ---------- undo ----------
    private boolean writeUndo(Location origin, BlockData[] before) {
        plugin.getDataFolder().mkdirs();
        Map<String, Integer> palette = new LinkedHashMap<>();
        List<int[]> entries = new ArrayList<>();
        for (int i = 0; i < before.length; i++) {
            if (before[i] == null) continue;
            entries.add(new int[]{i, palette.computeIfAbsent(before[i].getAsString(), k -> palette.size())});
        }
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(undoFile))))) {
            out.writeUTF(origin.getWorld().getName());
            out.writeInt(origin.getBlockX());
            out.writeInt(origin.getBlockY());
            out.writeInt(origin.getBlockZ());
            out.writeInt(palette.size());
            for (String s : palette.keySet()) out.writeUTF(s);
            out.writeInt(entries.size());
            for (int[] e : entries) { out.writeInt(e[0]); out.writeInt(e[1]); }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Undo gagal ditulis: " + ex);
            undoFile.delete();
            return false;
        }
    }

    public void undo(Player p) {
        if (busy || plugin.game().running()) { Msg.send(p, "&cSila tunggu / tamatkan perlawanan dahulu."); return; }
        if (!undoFile.exists()) { Msg.send(p, "&cTiada peta untuk dipadam."); return; }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(undoFile))))) {
            World w = Bukkit.getWorld(in.readUTF());
            if (w == null) { Msg.send(p, "&cDunia peta tidak dimuatkan."); return; }
            Location origin = new Location(w, in.readInt(), in.readInt(), in.readInt());
            BlockData[] palette = new BlockData[in.readInt()];
            for (int i = 0; i < palette.length; i++) palette[i] = Bukkit.createBlockData(in.readUTF());
            int[][] entries = new int[in.readInt()][2];
            for (int[] e : entries) { e[0] = in.readInt(); e[1] = in.readInt(); }
            busy = true;
            removeEntities(origin);
            batched(entries.length, i -> cell(origin, entries[i][0]).getBlock().setBlockData(palette[entries[i][1]], false), () -> true, () -> {
                removeEntities(origin);
                undoFile.delete();
                plugin.getConfig().set("arena", null);
                plugin.saveConfig();
                busy = false;
                Msg.send(p, "&aPeta telah dipadam dan kawasan dipulihkan.");
            });
        } catch (IOException ex) {
            Msg.send(p, "&cFail undo rosak: " + ex.getMessage());
        }
    }

    private void removeEntities(Location origin) {
        World w = origin.getWorld();
        for (int cx = origin.getBlockX() >> 4; cx <= (origin.getBlockX() + 119) >> 4; cx++)
            for (int cz = origin.getBlockZ() >> 4; cz <= (origin.getBlockZ() + 119) >> 4; cz++) {
                Chunk chunk = w.getChunkAt(cx, cz);
                chunk.getEntities(); // forces entity loading
                for (Entity e : chunk.getEntities()) if (e.getScoreboardTags().contains("vmm_map")) e.remove();
            }
    }

    // ---------- arena queries ----------
    private Location parse(String s) {
        World w = Bukkit.getWorld(plugin.getConfig().getString("arena.world", ""));
        if (w == null || s == null) return null;
        String[] a = s.split(",");
        return new Location(w, Integer.parseInt(a[0]) + .5, Integer.parseInt(a[1]), Integer.parseInt(a[2]) + .5);
    }

    public List<Location> points(String path) {
        List<Location> out = new ArrayList<>();
        for (String s : plugin.getConfig().getStringList(path)) {
            Location l = parse(s);
            if (l != null) out.add(l);
        }
        return out;
    }

    public Location point(String path) {
        if (path.equals("lobby")) return plugin.getConfig().getLocation("lobby");
        return parse(plugin.getConfig().getString(path));
    }

    public void setLobby(Location l) {
        plugin.getConfig().set("lobby", l);
        plugin.saveConfig();
    }

    public boolean inArena(Location l) {
        List<Integer> o = plugin.getConfig().getIntegerList("arena.origin");
        if (o.size() != 3 || l.getWorld() == null || !l.getWorld().getName().equals(plugin.getConfig().getString("arena.world"))) return false;
        int x = l.getBlockX() - o.get(0), y = l.getBlockY() - o.get(1), z = l.getBlockZ() - o.get(2);
        return Blueprint.inside(x, y, z);
    }

    public boolean fellOut(Location l) {
        List<Integer> o = plugin.getConfig().getIntegerList("arena.origin");
        return o.size() == 3 && (l.getY() < o.get(1) - 6 || !inArena(l) && l.getY() < o.get(1));
    }

    /** Portal particles dripping from the stalactites, only when someone is around. */
    public void ambient() {
        List<String> drips = plugin.getConfig().getStringList("arena.drips");
        if (drips.isEmpty()) return;
        for (int i = 0; i < 12; i++) {
            Location l = parse(drips.get(random.nextInt(drips.size())));
            if (l != null && !l.getWorld().getPlayers().isEmpty() && l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) {
                l.getWorld().spawnParticle(Particle.PORTAL, l, 15, 0.3, 0.5, 0.3, 0.1);
            }
        }
    }
}
