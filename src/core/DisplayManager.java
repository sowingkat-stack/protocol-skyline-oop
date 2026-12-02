package core;

import main.GamePanel;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

/**
 * Mengelola perpindahan aman antara mode Windowed, Borderless Window, dan Fullscreen.
 * Menyimpan preferensi pengguna ke display.properties.
 */
public class DisplayManager {

    private static final String CONFIG_FILE = "display.properties";

    private final JFrame frame;
    private final GamePanel panel;
    private volatile ScreenMode currentMode;

    public DisplayManager(JFrame frame, GamePanel panel) {
        this.frame = frame;
        this.panel = panel;
        this.currentMode = loadSavedMode();
    }

    public ScreenMode getCurrentMode() {
        return currentMode;
    }

    public ScreenMode cycleMode() {
        ScreenMode next = currentMode.next();
        setMode(next);
        return next;
    }

    public void setMode(ScreenMode mode) {
        if (mode == null) {
            return;
        }
        this.currentMode = mode;
        saveMode(mode);
        applyCurrentMode();
    }

    public void applyCurrentMode() {
        final ScreenMode targetMode = this.currentMode;
        Runnable task = () -> applyModeOnEdt(targetMode);
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private void applyModeOnEdt(ScreenMode mode) {
        GraphicsDevice device = resolveActiveDevice();

        // Lepaskan exclusive fullscreen terlebih dahulu sebelum dispose/reconfigure
        if (device.getFullScreenWindow() == frame) {
            device.setFullScreenWindow(null);
        }

        boolean wasDisplayable = frame.isDisplayable();
        if (wasDisplayable) {
            frame.dispose();
        }

        GraphicsConfiguration gc = device.getDefaultConfiguration();
        Rectangle screenBounds = gc.getBounds();

        switch (mode) {
            case WINDOWED:
                frame.setUndecorated(false);
                frame.setResizable(true);
                frame.setExtendedState(JFrame.NORMAL);
                panel.setPreferredSize(new Dimension(GamePanel.SCREEN_WIDTH, GamePanel.SCREEN_HEIGHT));
                frame.pack();
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);
                break;

            case BORDERLESS:
                frame.setUndecorated(true);
                frame.setResizable(false);
                frame.setExtendedState(JFrame.NORMAL);
                frame.setBounds(screenBounds);
                frame.setVisible(true);
                break;

            case FULLSCREEN:
                frame.setUndecorated(true);
                frame.setResizable(false);
                frame.setExtendedState(JFrame.NORMAL);
                frame.setBounds(screenBounds);
                frame.setVisible(true);
                if (device.isFullScreenSupported()) {
                    device.setFullScreenWindow(frame);
                }
                break;
        }

        frame.validate();
        frame.toFront();
        panel.requestFocusInWindow();
        SwingUtilities.invokeLater(panel::requestFocusInWindow);
    }

    private GraphicsDevice resolveActiveDevice() {
        GraphicsConfiguration gc = frame.getGraphicsConfiguration();
        if (gc != null && gc.getDevice() != null) {
            return gc.getDevice();
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
    }

    private ScreenMode loadSavedMode() {
        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            return ScreenMode.WINDOWED;
        }
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(file)) {
            props.load(fis);
            String val = props.getProperty("screenMode", ScreenMode.WINDOWED.name());
            return ScreenMode.valueOf(val.trim());
        } catch (Exception ignored) {
            return ScreenMode.WINDOWED;
        }
    }

    private void saveMode(ScreenMode mode) {
        Properties props = new Properties();
        props.setProperty("screenMode", mode.name());
        try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
            props.store(fos, "PROTOCOL: SKYLINE Display Settings");
        } catch (Exception ignored) {
        }
    }
}