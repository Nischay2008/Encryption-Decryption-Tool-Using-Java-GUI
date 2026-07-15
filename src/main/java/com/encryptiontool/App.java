package com.encryptiontool;

import com.encryptiontool.ui.EncryptionToolFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Starts the desktop application on Swing's event dispatch thread. */
public final class App {
    private App() { }

    public static void main(String[] args) {
        setSystemLookAndFeel();
        SwingUtilities.invokeLater(() -> new EncryptionToolFrame().setVisible(true));
    }

    private static void setSystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Swing's cross-platform look and feel remains usable as a fallback.
        }
    }
}
