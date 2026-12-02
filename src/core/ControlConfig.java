package core;

import core.XboxControllerReader.XboxInput;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Menyimpan dan mengelola Custom Key & Xbox Controller Mapping.
 * Kode positif = KeyEvent.VK_*, kode negatif = tombol Mouse (-1 LMB, -2 MMB, -3 RMB).
 */
public class ControlConfig {

    public static final int MOUSE_LEFT = -1;
    public static final int MOUSE_MIDDLE = -2;
    public static final int MOUSE_RIGHT = -3;

    private static final String CONFIG_FILE = "controls.properties";

    private final Map<GameAction, Integer> primaryKbBindings = new EnumMap<>(GameAction.class);
    private final Map<GameAction, Integer> secondaryKbBindings = new EnumMap<>(GameAction.class);
    private final Map<GameAction, XboxInput> xboxBindings = new EnumMap<>(GameAction.class);

    public ControlConfig() {
        resetToIndustryDefaults();
        loadFromDisk();
    }

    public void resetToIndustryDefaults() {
        primaryKbBindings.clear();
        secondaryKbBindings.clear();
        xboxBindings.clear();

        // Standar Industri PC (WASD + Mouse / Ergonomic Keyboard)
        primaryKbBindings.put(GameAction.MOVE_LEFT, KeyEvent.VK_A);
        secondaryKbBindings.put(GameAction.MOVE_LEFT, KeyEvent.VK_LEFT);

        primaryKbBindings.put(GameAction.MOVE_RIGHT, KeyEvent.VK_D);
        secondaryKbBindings.put(GameAction.MOVE_RIGHT, KeyEvent.VK_RIGHT);

        primaryKbBindings.put(GameAction.AIM_UP, KeyEvent.VK_W);
        secondaryKbBindings.put(GameAction.AIM_UP, KeyEvent.VK_UP);

        primaryKbBindings.put(GameAction.JUMP, KeyEvent.VK_SPACE);
        secondaryKbBindings.put(GameAction.JUMP, 0);

        primaryKbBindings.put(GameAction.ATTACK, MOUSE_LEFT);
        secondaryKbBindings.put(GameAction.ATTACK, KeyEvent.VK_J);

        primaryKbBindings.put(GameAction.SKILL, MOUSE_RIGHT);
        secondaryKbBindings.put(GameAction.SKILL, KeyEvent.VK_K);

        primaryKbBindings.put(GameAction.DODGE, KeyEvent.VK_SHIFT);
        secondaryKbBindings.put(GameAction.DODGE, KeyEvent.VK_L);

        primaryKbBindings.put(GameAction.HEAL, KeyEvent.VK_Q);
        secondaryKbBindings.put(GameAction.HEAL, KeyEvent.VK_H);

        primaryKbBindings.put(GameAction.INTERACT, KeyEvent.VK_E);
        secondaryKbBindings.put(GameAction.INTERACT, 0);

        primaryKbBindings.put(GameAction.PAUSE, KeyEvent.VK_ESCAPE);
        secondaryKbBindings.put(GameAction.PAUSE, 0);

        // Standar Industri Xbox Controller (2D Action-Platformer / Soulslike)
        xboxBindings.put(GameAction.MOVE_LEFT, XboxInput.LS_LEFT);
        xboxBindings.put(GameAction.MOVE_RIGHT, XboxInput.LS_RIGHT);
        xboxBindings.put(GameAction.AIM_UP, XboxInput.LS_UP);
        xboxBindings.put(GameAction.JUMP, XboxInput.A);
        xboxBindings.put(GameAction.ATTACK, XboxInput.X);
        xboxBindings.put(GameAction.SKILL, XboxInput.Y);
        xboxBindings.put(GameAction.DODGE, XboxInput.B);
        xboxBindings.put(GameAction.HEAL, XboxInput.LB);
        xboxBindings.put(GameAction.INTERACT, XboxInput.RB);
        xboxBindings.put(GameAction.PAUSE, XboxInput.START);
    }

    public void rebindKeyboardOrMouse(GameAction targetAction, int newCode) {
        if (newCode == 0) return;

        int oldPrimary = primaryKbBindings.getOrDefault(targetAction, 0);
        // Jika tombol baru sudah dipakai aksi lain sebagai primary, tukar otomatis (smart swap)
        for (GameAction other : GameAction.values()) {
            if (other != targetAction && primaryKbBindings.getOrDefault(other, 0) == newCode) {
                primaryKbBindings.put(other, oldPrimary);
            }
            if (secondaryKbBindings.getOrDefault(other, 0) == newCode) {
                secondaryKbBindings.put(other, 0);
            }
        }

        primaryKbBindings.put(targetAction, newCode);
        if (secondaryKbBindings.getOrDefault(targetAction, 0) == newCode) {
            secondaryKbBindings.put(targetAction, 0);
        }
        saveToDisk();
    }

    public void rebindXbox(GameAction targetAction, XboxInput newInput) {
        if (newInput == null || newInput == XboxInput.NONE) return;

        XboxInput oldInput = xboxBindings.getOrDefault(targetAction, XboxInput.NONE);
        for (GameAction other : GameAction.values()) {
            if (other != targetAction && xboxBindings.get(other) == newInput) {
                xboxBindings.put(other, oldInput);
            }
        }
        xboxBindings.put(targetAction, newInput);
        saveToDisk();
    }

    public int getPrimaryKbCode(GameAction action) {
        return primaryKbBindings.getOrDefault(action, 0);
    }

    public int getSecondaryKbCode(GameAction action) {
        return secondaryKbBindings.getOrDefault(action, 0);
    }

    public XboxInput getXboxInput(GameAction action) {
        return xboxBindings.getOrDefault(action, XboxInput.NONE);
    }

    public String getKeyboardLabel(GameAction action) {
        int primary = getPrimaryKbCode(action);
        int secondary = getSecondaryKbCode(action);
        String pText = formatCode(primary);
        if (secondary != 0 && secondary != primary) {
            return pText + " / " + formatCode(secondary);
        }
        return pText;
    }

    public String getShortKeyboardLabel(GameAction action) {
        return formatCode(getPrimaryKbCode(action));
    }

    public String getXboxLabel(GameAction action) {
        XboxInput xi = getXboxInput(action);
        if (xi == XboxInput.LS_LEFT) return "LS LEFT / D-L";
        if (xi == XboxInput.LS_RIGHT) return "LS RIGHT / D-R";
        if (xi == XboxInput.LS_UP) return "LS UP / D-UP";
        return xi.getLabel();
    }

    public static String formatCode(int code) {
        if (code == 0) return "---";
        if (code == MOUSE_LEFT) return "MOUSE LEFT";
        if (code == MOUSE_MIDDLE) return "MOUSE MID";
        if (code == MOUSE_RIGHT) return "MOUSE RIGHT";
        if (code == KeyEvent.VK_SHIFT) return "LEFT SHIFT";
        if (code == KeyEvent.VK_CONTROL) return "CTRL";
        if (code == KeyEvent.VK_ALT) return "ALT";
        if (code == KeyEvent.VK_SPACE) return "SPACE";
        if (code == KeyEvent.VK_ESCAPE) return "ESC";
        return KeyEvent.getKeyText(code).toUpperCase();
    }

    public static int mouseButtonToCode(int awtButton) {
        switch (awtButton) {
            case MouseEvent.BUTTON1: return MOUSE_LEFT;
            case MouseEvent.BUTTON2: return MOUSE_MIDDLE;
            case MouseEvent.BUTTON3: return MOUSE_RIGHT;
            default: return 0;
        }
    }

    public void saveToDisk() {
        Properties props = new Properties();
        for (GameAction action : GameAction.values()) {
            props.setProperty("kb1." + action.name(), String.valueOf(getPrimaryKbCode(action)));
            props.setProperty("kb2." + action.name(), String.valueOf(getSecondaryKbCode(action)));
            props.setProperty("xbox." + action.name(), getXboxInput(action).name());
        }
        try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
            props.store(fos, "PROTOCOL: SKYLINE Custom Control Mapping");
        } catch (Exception ignored) {
        }
    }

    public void loadFromDisk() {
        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            return;
        }
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(file)) {
            props.load(fis);
            for (GameAction action : GameAction.values()) {
                String k1 = props.getProperty("kb1." + action.name());
                if (k1 != null) {
                    primaryKbBindings.put(action, Integer.parseInt(k1.trim()));
                }
                String k2 = props.getProperty("kb2." + action.name());
                if (k2 != null) {
                    secondaryKbBindings.put(action, Integer.parseInt(k2.trim()));
                }
                String xb = props.getProperty("xbox." + action.name());
                if (xb != null) {
                    xboxBindings.put(action, XboxInput.valueOf(xb.trim()));
                }
            }
        } catch (Exception ignored) {
            resetToIndustryDefaults();
        }
    }
}