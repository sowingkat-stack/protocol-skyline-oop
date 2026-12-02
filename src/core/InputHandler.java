package core;

import core.XboxControllerReader.XboxInput;

import java.awt.Component;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Arrays;

public class InputHandler implements KeyListener, MouseListener {

    private static final int KEY_COUNT = 512;
    private static final int MOUSE_COUNT = 8;

    private final boolean[] rawKeys = new boolean[KEY_COUNT];
    private final boolean[] justPressedKeyBuffer = new boolean[KEY_COUNT];
    private final boolean[] currentKeys = new boolean[KEY_COUNT];
    private final boolean[] justPressedKeys = new boolean[KEY_COUNT];

    private final boolean[] rawMouse = new boolean[MOUSE_COUNT];
    private final boolean[] justPressedMouseBuffer = new boolean[MOUSE_COUNT];
    private final boolean[] currentMouse = new boolean[MOUSE_COUNT];
    private final boolean[] justPressedMouse = new boolean[MOUSE_COUNT];

    private volatile int lastCapturedKbOrMouseCode = 0;
    private volatile boolean captureKbArmed = false;

    private final ControlConfig config;
    private final XboxControllerReader xbox;

    public InputHandler() {
        this.config = new ControlConfig();
        this.xbox = new XboxControllerReader();
    }

    public synchronized void update() {
        System.arraycopy(rawKeys, 0, currentKeys, 0, KEY_COUNT);
        System.arraycopy(justPressedKeyBuffer, 0, justPressedKeys, 0, KEY_COUNT);
        Arrays.fill(justPressedKeyBuffer, false);

        System.arraycopy(rawMouse, 0, currentMouse, 0, MOUSE_COUNT);
        System.arraycopy(justPressedMouseBuffer, 0, justPressedMouse, 0, MOUSE_COUNT);
        Arrays.fill(justPressedMouseBuffer, false);

        xbox.update();
    }

    // --- Unified Action Queries (Keyboard + Mouse + Xbox Controller) ---

    public boolean isActionDown(GameAction action) {
        if (isCodeDown(config.getPrimaryKbCode(action)) || isCodeDown(config.getSecondaryKbCode(action))) {
            return true;
        }
        XboxInput xi = config.getXboxInput(action);
        if (xbox.isDown(xi)) {
            return true;
        }
        // D-Pad selalu ikut mendukung navigasi/gerak bersama Left Stick
        if (action == GameAction.MOVE_LEFT && xi == XboxInput.LS_LEFT && xbox.isDown(XboxInput.DPAD_LEFT)) {
            return true;
        }
        if (action == GameAction.MOVE_RIGHT && xi == XboxInput.LS_RIGHT && xbox.isDown(XboxInput.DPAD_RIGHT)) {
            return true;
        }
        if (action == GameAction.AIM_UP && xi == XboxInput.LS_UP && xbox.isDown(XboxInput.DPAD_UP)) {
            return true;
        }
        return false;
    }

    public boolean isActionJustPressed(GameAction action) {
        if (isCodeJustPressed(config.getPrimaryKbCode(action)) || isCodeJustPressed(config.getSecondaryKbCode(action))) {
            return true;
        }
        XboxInput xi = config.getXboxInput(action);
        if (xbox.isJustPressed(xi)) {
            return true;
        }
        if (action == GameAction.MOVE_LEFT && xi == XboxInput.LS_LEFT && xbox.isJustPressed(XboxInput.DPAD_LEFT)) {
            return true;
        }
        if (action == GameAction.MOVE_RIGHT && xi == XboxInput.LS_RIGHT && xbox.isJustPressed(XboxInput.DPAD_RIGHT)) {
            return true;
        }
        if (action == GameAction.AIM_UP && xi == XboxInput.LS_UP && xbox.isJustPressed(XboxInput.DPAD_UP)) {
            return true;
        }
        return false;
    }

    private boolean isCodeDown(int code) {
        if (code > 0 && code < KEY_COUNT) {
            return currentKeys[code];
        }
        if (code < 0) {
            int btn = -code;
            return btn < MOUSE_COUNT && currentMouse[btn];
        }
        return false;
    }

    private boolean isCodeJustPressed(int code) {
        if (code > 0 && code < KEY_COUNT) {
            return justPressedKeys[code];
        }
        if (code < 0) {
            int btn = -code;
            return btn < MOUSE_COUNT && justPressedMouse[btn];
        }
        return false;
    }

    // --- Raw Key Queries (untuk shortcut debug & navigasi UI) ---

    public boolean isKeyDown(int keyCode) {
        return keyCode >= 0 && keyCode < KEY_COUNT && currentKeys[keyCode];
    }

    public boolean isKeyJustPressed(int keyCode) {
        return keyCode >= 0 && keyCode < KEY_COUNT && justPressedKeys[keyCode];
    }

    // --- Capture Input untuk Menu Custom Control Mapping ---

    public synchronized void armKeyboardOrMouseCapture() {
        lastCapturedKbOrMouseCode = 0;
        captureKbArmed = true;
    }

    public synchronized int consumeCapturedKeyboardOrMouse() {
        int code = lastCapturedKbOrMouseCode;
        if (code != 0) {
            lastCapturedKbOrMouseCode = 0;
            captureKbArmed = false;
        }
        return code;
    }

    public synchronized void cancelCapture() {
        captureKbArmed = false;
        lastCapturedKbOrMouseCode = 0;
    }

    public XboxInput consumeCapturedXboxInput() {
        return xbox.consumeAnyJustPressed();
    }

    public synchronized void resetAllKeys() {
        Arrays.fill(rawKeys, false);
        Arrays.fill(justPressedKeyBuffer, false);
        Arrays.fill(currentKeys, false);
        Arrays.fill(justPressedKeys, false);
        Arrays.fill(rawMouse, false);
        Arrays.fill(justPressedMouseBuffer, false);
        Arrays.fill(currentMouse, false);
        Arrays.fill(justPressedMouse, false);
    }

    @Override
    public synchronized void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code >= 0 && code < KEY_COUNT) {
            if (!rawKeys[code]) {
                justPressedKeyBuffer[code] = true;
                if (captureKbArmed && code != KeyEvent.VK_UNDEFINED) {
                    lastCapturedKbOrMouseCode = code;
                }
            }
            rawKeys[code] = true;
        }
    }

    @Override
    public synchronized void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code >= 0 && code < KEY_COUNT) {
            rawKeys[code] = false;
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {}

    @Override
    public synchronized void mousePressed(MouseEvent e) {
        if (e.getSource() instanceof Component) {
            ((Component) e.getSource()).requestFocusInWindow();
        }
        int btn = e.getButton();
        if (btn >= 0 && btn < MOUSE_COUNT) {
            if (!rawMouse[btn]) {
                justPressedMouseBuffer[btn] = true;
                int mappedCode = ControlConfig.mouseButtonToCode(btn);
                if (captureKbArmed && mappedCode != 0) {
                    lastCapturedKbOrMouseCode = mappedCode;
                }
            }
            rawMouse[btn] = true;
        }
    }

    @Override
    public synchronized void mouseReleased(MouseEvent e) {
        int btn = e.getButton();
        if (btn >= 0 && btn < MOUSE_COUNT) {
            rawMouse[btn] = false;
        }
    }

    @Override
    public void mouseClicked(MouseEvent e) {}

    @Override
    public void mouseEntered(MouseEvent e) {}

    @Override
    public void mouseExited(MouseEvent e) {}

    public ControlConfig getConfig() { return config; }
    public XboxControllerReader getXbox() { return xbox; }
}