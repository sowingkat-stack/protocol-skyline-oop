package core;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.Arrays;

public class InputHandler implements KeyListener {

    private static final int KEY_COUNT = 512;

    private final boolean[] rawKeys = new boolean[KEY_COUNT];
    private final boolean[] justPressedBuffer = new boolean[KEY_COUNT];

    private final boolean[] currentKeys = new boolean[KEY_COUNT];
    private final boolean[] justPressed = new boolean[KEY_COUNT];

    private int lastJustPressedKeyCode = -1;

    public synchronized void update() {
        System.arraycopy(rawKeys, 0, currentKeys, 0, KEY_COUNT);
        System.arraycopy(justPressedBuffer, 0, justPressed, 0, KEY_COUNT);
        Arrays.fill(justPressedBuffer, false);
    }

    public boolean isKeyDown(int keyCode) {
        if (keyCode < 0 || keyCode >= KEY_COUNT) {
            return false;
        }
        return currentKeys[keyCode];
    }

    public boolean isKeyJustPressed(int keyCode) {
        if (keyCode < 0 || keyCode >= KEY_COUNT) {
            return false;
        }
        return justPressed[keyCode];
    }

    public int getLastJustPressedKeyCode() {
        return lastJustPressedKeyCode;
    }

    public synchronized void resetAllKeys() {
        Arrays.fill(rawKeys, false);
        Arrays.fill(justPressedBuffer, false);
        Arrays.fill(currentKeys, false);
        Arrays.fill(justPressed, false);
    }

    @Override
    public synchronized void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code >= 0 && code < KEY_COUNT) {
            if (!rawKeys[code]) {
                justPressedBuffer[code] = true;
                lastJustPressedKeyCode = code;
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
    public void keyTyped(KeyEvent e) {
        // Tidak digunakan untuk kontrol real-time
    }
}