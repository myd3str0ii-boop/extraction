package fr.extractionmode.data;

import fr.extractionmode.config.ServerConfig;
import net.minecraft.nbt.CompoundTag;

import java.util.LinkedHashMap;
import java.util.Map;

/** État persistant d'un joueur (mode, banque, loadout, mission en cours). */
public class PlayerProfile {
    public enum State { LOBBY, STARTING, RUNNING, EXPIRED, EXTRACTING }

    public static class Equip {
        public String id;
        public int lives;
        public Equip(String id, int lives) { this.id = id; this.lives = lives; }
    }

    public boolean inMode;
    public State state = State.LOBBY;
    public int bank;
    public int earned, quota, ticksLeft, totalTicks, countdown;
    public String primary = Catalog.DEFAULT_PRIMARY;
    /** clé = nom du AttachmentType TACZ (SCOPE, MUZZLE, STOCK, GRIP, LASER, EXTENDED_MAG) */
    public final Map<String, Equip> equipment = new LinkedHashMap<>();

    public boolean hasReturn;
    public String retDim = "minecraft:overworld";
    public double retX, retY, retZ;
    public float retYaw;
    public int prevMode;

    public boolean inRun() {
        return state == State.RUNNING || state == State.EXPIRED || state == State.EXTRACTING;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("inMode", inMode);
        t.putString("state", state.name());
        t.putInt("bank", bank);
        t.putInt("earned", earned);
        t.putInt("quota", quota);
        t.putInt("ticksLeft", ticksLeft);
        t.putInt("totalTicks", totalTicks);
        t.putInt("countdown", countdown);
        t.putString("primary", primary);
        CompoundTag eq = new CompoundTag();
        for (Map.Entry<String, Equip> e : equipment.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("id", e.getValue().id);
            c.putInt("lives", e.getValue().lives);
            eq.put(e.getKey(), c);
        }
        t.put("equip", eq);
        t.putBoolean("hasReturn", hasReturn);
        t.putString("retDim", retDim);
        t.putDouble("retX", retX);
        t.putDouble("retY", retY);
        t.putDouble("retZ", retZ);
        t.putFloat("retYaw", retYaw);
        t.putInt("prevMode", prevMode);
        return t;
    }

    public static PlayerProfile load(CompoundTag t) {
        PlayerProfile p = new PlayerProfile();
        p.inMode = t.getBoolean("inMode");
        try { p.state = State.valueOf(t.getString("state")); } catch (IllegalArgumentException ignored) { }
        p.bank = t.getInt("bank");
        p.earned = t.getInt("earned");
        p.quota = t.getInt("quota");
        p.ticksLeft = t.getInt("ticksLeft");
        p.totalTicks = t.getInt("totalTicks");
        p.countdown = t.getInt("countdown");
        if (t.contains("primary")) p.primary = t.getString("primary");
        CompoundTag eq = t.getCompound("equip");
        for (String k : eq.getAllKeys()) {
            CompoundTag c = eq.getCompound(k);
            p.equipment.put(k, new Equip(c.getString("id"), c.getInt("lives")));
        }
        p.hasReturn = t.getBoolean("hasReturn");
        if (t.contains("retDim")) p.retDim = t.getString("retDim");
        p.retX = t.getDouble("retX");
        p.retY = t.getDouble("retY");
        p.retZ = t.getDouble("retZ");
        p.retYaw = t.getFloat("retYaw");
        p.prevMode = t.getInt("prevMode");
        return p;
    }
}
