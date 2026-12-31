package my.voidmm.game;

import java.util.UUID;

public final class PlayerData {
    public final UUID id;
    public final String name;
    public Role role = Role.INNOCENT;
    public boolean alive = true;
    public int gold;
    public boolean shielded, medicUsed;
    public long knifeReadyAt, bowReadyAt, invulnerableUntil, compassUntil;

    PlayerData(UUID id, String name) {
        this.id = id;
        this.name = name;
    }
}
