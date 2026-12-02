package main;

import core.DisplayManager;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame window = new JFrame("PROTOCOL: SKYLINE");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            GamePanel gamePanel = new GamePanel();
            window.setContentPane(gamePanel);

            DisplayManager displayManager = new DisplayManager(window, gamePanel);
            gamePanel.setDisplayManager(displayManager);
            displayManager.applyCurrentMode();

            gamePanel.startGameLoop();
        });
    }
}