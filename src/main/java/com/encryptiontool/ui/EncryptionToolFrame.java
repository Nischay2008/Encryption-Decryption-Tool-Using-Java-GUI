package com.encryptiontool.ui;

import com.encryptiontool.crypto.CryptoException;
import com.encryptiontool.crypto.FileCryptoService;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.nio.file.Path;
import java.util.Arrays;

/** The primary application window. Long-running crypto work runs off the UI thread. */
public final class EncryptionToolFrame extends JFrame {
    private final FileCryptoService cryptoService = new FileCryptoService();
    private final JTextField inputField = new JTextField();
    private final JTextField outputField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JPasswordField confirmationField = new JPasswordField();
    private final JRadioButton encryptMode = new JRadioButton("Encrypt", true);
    private final JRadioButton decryptMode = new JRadioButton("Decrypt");
    private final JButton runButton = new JButton("Encrypt File");
    private final JLabel statusLabel = new JLabel("Ready");

    public EncryptionToolFrame() {
        super("Encryption Decryption Tool");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(650, 360));
        setLocationByPlatform(true);
        inputField.setEditable(false);
        outputField.setEditable(false);
        buildUi();
        pack();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildForm(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new GridLayout(2, 1, 0, 3));
        JLabel title = new JLabel("Secure File Encryption");
        title.setFont(title.getFont().deriveFont(20f));
        header.add(title);
        header.add(new JLabel("AES-256-GCM with password-based key derivation"));
        return header;
    }

    private JPanel buildForm() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 0, 6, 6);
        c.anchor = GridBagConstraints.WEST;

        ButtonGroup group = new ButtonGroup();
        group.add(encryptMode);
        group.add(decryptMode);
        JPanel modes = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        modes.add(encryptMode);
        modes.add(decryptMode);
        encryptMode.addActionListener(this::modeChanged);
        decryptMode.addActionListener(this::modeChanged);
        addRow(panel, c, 0, "Operation", modes, null);
        addRow(panel, c, 1, "Input file", inputField, button("Browse", e -> chooseInput()));
        addRow(panel, c, 2, "Output file", outputField, button("Save as", e -> chooseOutput()));
        addRow(panel, c, 3, "Password", passwordField, null);
        addRow(panel, c, 4, "Confirm password", confirmationField, null);
        return panel;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        footer.add(statusLabel, BorderLayout.WEST);
        runButton.addActionListener(e -> runOperation());
        footer.add(runButton, BorderLayout.EAST);
        return footer;
    }

    private static JButton button(String label, java.awt.event.ActionListener listener) {
        JButton button = new JButton(label);
        button.addActionListener(listener);
        return button;
    }

    private static void addRow(JPanel panel, GridBagConstraints c, int row, String label, java.awt.Component field,
                               JButton action) {
        c.gridx = 0; c.gridy = row; c.weightx = 0; c.fill = GridBagConstraints.NONE;
        panel.add(new JLabel(label + ":"), c);
        c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(field, c);
        if (action != null) {
            c.gridx = 2; c.weightx = 0; c.fill = GridBagConstraints.NONE;
            panel.add(action, c);
        }
    }

    private void modeChanged(ActionEvent ignored) {
        boolean encrypting = encryptMode.isSelected();
        confirmationField.setEnabled(encrypting);
        runButton.setText(encrypting ? "Encrypt File" : "Decrypt File");
        if (!outputField.getText().isBlank()) outputField.setText("");
    }

    private void chooseInput() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            inputField.setText(chooser.getSelectedFile().toPath().toAbsolutePath().toString());
            outputField.setText("");
        }
    }

    private void chooseOutput() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogType(JFileChooser.SAVE_DIALOG);
        chooser.setFileFilter(new FileNameExtensionFilter("Encrypted files (*.enc)", "enc"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path selected = chooser.getSelectedFile().toPath().toAbsolutePath();
            if (encryptMode.isSelected() && !selected.toString().endsWith(".enc")) {
                selected = Path.of(selected + ".enc");
            }
            outputField.setText(selected.toString());
        }
    }

    private void runOperation() {
        char[] password = passwordField.getPassword();
        char[] confirmation = confirmationField.getPassword();
        try {
            if (inputField.getText().isBlank() || outputField.getText().isBlank()) {
                throw new CryptoException("Choose both an input file and an output location.");
            }
            if (encryptMode.isSelected() && !Arrays.equals(password, confirmation)) {
                throw new CryptoException("Password confirmation does not match.");
            }
            Path input = Path.of(inputField.getText());
            Path output = Path.of(outputField.getText());
            boolean encrypting = encryptMode.isSelected();
            setBusy(true, encrypting ? "Encrypting file..." : "Decrypting file...");
            new CryptoWorker(input, output, password, encrypting).execute();
            password = null; // Worker owns this array and clears it after use.
        } catch (CryptoException | RuntimeException e) {
            showError(e.getMessage());
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
            passwordField.setText("");
            confirmationField.setText("");
        }
    }

    private void setBusy(boolean busy, String status) {
        runButton.setEnabled(!busy);
        statusLabel.setText(status);
    }

    private void showError(String message) {
        statusLabel.setText("Operation not completed");
        JOptionPane.showMessageDialog(this, message, "Encryption Tool", JOptionPane.ERROR_MESSAGE);
    }

    private final class CryptoWorker extends SwingWorker<Void, Void> {
        private final Path input;
        private final Path output;
        private final char[] password;
        private final boolean encrypting;

        private CryptoWorker(Path input, Path output, char[] password, boolean encrypting) {
            this.input = input; this.output = output; this.password = password; this.encrypting = encrypting;
        }

        @Override protected Void doInBackground() throws Exception {
            try {
                if (encrypting) cryptoService.encrypt(input, output, password);
                else cryptoService.decrypt(input, output, password);
                return null;
            } finally {
                Arrays.fill(password, '\0');
            }
        }

        @Override protected void done() {
            setBusy(false, "Ready");
            try {
                get();
                statusLabel.setText(encrypting ? "Encryption completed successfully" : "Decryption completed successfully");
                JOptionPane.showMessageDialog(EncryptionToolFrame.this,
                        "Output saved to:\n" + output, "Encryption Tool", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                showError(cause.getMessage() == null ? "The operation failed." : cause.getMessage());
            }
        }
    }
}
