package my.voidmm.map;

import java.util.*;
import java.util.function.BiConsumer;
import org.bukkit.Location;
import org.bukkit.World;

/** The citadel planned in memory. Coordinates: x,z 0..119, y -22..25; y=0 is the ground floor. null = leave as is. */
public final class Blueprint {
    public static final int SIZE = 120, MIN_Y = -22, MAX_Y = 25, HEIGHT = MAX_Y - MIN_Y + 1;

    public final String[] cells = new String[SIZE * SIZE * HEIGHT];
    public final List<int[]> spawns = new ArrayList<>(), gold = new ArrayList<>(), drips = new ArrayList<>();
    /** Entities and tile contents, applied after blocks. Second argument is the (0,0,0) corner. */
    public final List<BiConsumer<World, Location>> decor = new ArrayList<>();

    static int index(int x, int y, int z) { return ((y - MIN_Y) * SIZE + z) * SIZE + x; }
    static boolean inside(int x, int y, int z) { return x >= 0 && x < SIZE && z >= 0 && z < SIZE && y >= MIN_Y && y <= MAX_Y; }

    public void set(int x, int y, int z, String b) { if (inside(x, y, z)) cells[index(x, y, z)] = b; }
    public String get(int x, int y, int z) { return inside(x, y, z) ? cells[index(x, y, z)] : null; }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, String b) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, b);
    }

    public boolean empty(int x, int y, int z) {
        String s = get(x, y, z);
        return s == null || s.equals("air");
    }

    private static String type(String s) {
        if (s == null) return "air";
        int i = s.indexOf('[');
        return i < 0 ? s : s.substring(0, i);
    }

    private static boolean solid(String t) {
        return t.endsWith("_bricks") || t.endsWith("_block") || t.endsWith("_pillar") || t.endsWith("stone")
                || t.endsWith("glass") || t.endsWith("planks") || t.equals("sea_lantern") || t.equals("bookshelf")
                || t.equals("obsidian") || t.endsWith("nylium");
    }

    /** Blocks are placed without physics, so fences, bars, walls and chorus need their joins set by hand. */
    void connect() {
        String[] names = {"north", "south", "west", "east", "up", "down"};
        int[][] dirs = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        for (int x = 0; x < SIZE; x++)
            for (int y = MIN_Y; y <= MAX_Y; y++)
                for (int z = 0; z < SIZE; z++) {
                    String t = type(get(x, y, z));
                    boolean chorus = t.equals("chorus_plant");
                    boolean wall = t.endsWith("_wall");
                    if (!chorus && !wall && !t.equals("iron_bars") && !t.endsWith("_fence")) continue;
                    List<String> props = new ArrayList<>();
                    for (int i = 0; i < (chorus ? 6 : 4); i++) {
                        String n = type(get(x + dirs[i][0], y + dirs[i][1], z + dirs[i][2]));
                        boolean join = chorus
                                ? n.startsWith("chorus") || (i == 5 && n.equals("end_stone"))
                                : n.equals(t) || solid(n);
                        props.add(names[i] + "=" + (wall ? (join ? "low" : "none") : join));
                    }
                    if (wall) props.add("up=true");
                    set(x, y, z, t + "[" + String.join(",", props) + "]");
                }
    }
}
