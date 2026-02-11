package com.example.mypackage;

import javax.smartcardio.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.Arrays;

public class PinGUI extends JFrame {

    private static JPasswordField pinField;
    private static JLabel statusLabel;
    private static JButton authButton; 
    private static JLabel[] boxes = new JLabel[4];
    
    private Card card;
    private static CardChannel channel;
    private static final String APPLET_AID = "A000000001010102";

    private static Color original = new Color(33, 150, 243);

    public PinGUI() {
        setSize(400, 360);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        Color background = new Color(240, 240, 240);

        JPanel mainPanel = new JPanel();
        mainPanel.setBackground(background);
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(30, 20, 60, 20));
        add(mainPanel);

        // ====== TITLE ======
        JLabel title = new JLabel("Entrez votre PIN");
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        mainPanel.add(title);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 25)));

        // ====== PIN FIELD (hidden real field) ======
        pinField = new JPasswordField(4);
        pinField.setEchoChar('*');
        pinField.setForeground(background); // invisible visuellement
        pinField.setBackground(background);
        pinField.setCaretColor(background);
        pinField.setBorder(null);
        pinField.setPreferredSize(new Dimension(0, 0));
        pinField.setMaximumSize(new Dimension(0, 0));
        pinField.setFocusable(true);
        mainPanel.add(pinField);

        // ====== VISUAL PIN BOXES ======
        JPanel pinBoxesPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        pinBoxesPanel.setBackground(background);
        for (int i = 0; i < 4; i++) {
            boxes[i] = new JLabel();
            boxes[i].setPreferredSize(new Dimension(48, 60));
            boxes[i].setOpaque(true);
            boxes[i].setBackground(new Color(220, 220, 220));
            pinBoxesPanel.add(boxes[i]);
        }
        mainPanel.add(pinBoxesPanel);

        pinField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void update() {
                char[] pwd = pinField.getPassword();
                for (int i = 0; i < 4; i++) {
                    boxes[i].setBackground(new Color(220, 220, 220));
                    boxes[i].setText("");
                    if (i < pwd.length) {
                        boxes[i].setText("*");
                        boxes[i].setBorder(BorderFactory.createEmptyBorder(9, 0, 0, 0));
                        boxes[i].setFont(new Font("Segoe UI", Font.BOLD, 44));
                        boxes[i].setHorizontalAlignment(SwingConstants.CENTER);
                        boxes[i].setForeground(new Color(40, 40, 40));
                    }
                }
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { update(); }
        });

        SwingUtilities.invokeLater(() -> pinField.requestFocusInWindow());
        mainPanel.add(Box.createRigidArea(new Dimension(0, 25)));

        // ====== STATUS ======
        statusLabel = new JLabel(" ");
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        statusLabel.setForeground(Color.DARK_GRAY);
        statusLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        mainPanel.add(statusLabel);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ====== AUTH BUTTON ======
        authButton = new JButton("Authentication");
        authButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        authButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        authButton.setBackground(original);
        authButton.setForeground(Color.WHITE);
        authButton.setFocusPainted(false);
        authButton.setBorder(BorderFactory.createEmptyBorder(12, 50, 12, 50));
        authButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        mainPanel.add(authButton);
        authButton.addActionListener(this::authenticate);

        // ====== CONNECT CARD ======
        connectCard();
        
        testBlockedCard();
        
    }

    private static void disableUIForBlockedCard() {
    	
    	float factor = 0.55f;
    	Color darker = new Color(
    	    Math.max((int)(original.getRed() * factor), 0),
    	    Math.max((int)(original.getGreen() * factor), 0),
    	    Math.max((int)(original.getBlue() * factor), 0)
    	);
    	
        pinField.setEnabled(false);
        authButton.setEnabled(false);
        authButton.setBackground(darker);
        
        for (JLabel box : boxes) {
            box.setBackground(new Color(180, 180, 180));
            box.setText("");
        }
        log("Carte bloquée !");
    }

    private void connectCard() {
        try {
            TerminalFactory tf = TerminalFactory.getDefault();
            CardTerminal terminal = tf.terminals().list().get(0);
            if (!terminal.isCardPresent()) {
                log("No card present");
                return;
            }
            card = terminal.connect("*");
            channel = card.getBasicChannel();
            selectApplet();
        } catch (Exception e) {
            log("Connection error: " + e.getMessage());
        }
    }

    private void selectApplet() throws Exception {
        byte[] aidBytes = hexStringToByteArray(APPLET_AID);
        ResponseAPDU resp = channel.transmit(new CommandAPDU(0x00, 0xA4, 0x04, 0x00, aidBytes));
        if (resp.getSW() == 0x9000) {
            setTitle("JavaCard PIN Auth (statut : connecté)");
        }
    }

    private void authenticate(ActionEvent e) {
        try {
            if (channel == null) {
                log("Carte non connectée.");
                return;
            }
            
            char[] pinCharsComplet = pinField.getPassword();
            
            if ( pinCharsComplet.length == 0 ) {
            	log("Vous n'avez pas entré de PIN");
            	SwingUtilities.invokeLater(() -> pinField.requestFocusInWindow());
            	return;
            }
            
            if( pinCharsComplet.length <= 3 ) {
            	log("PIN trop court");
            	SwingUtilities.invokeLater(() -> pinField.requestFocusInWindow());
            	return;
            }
            
            char[] pinChars = Arrays.copyOfRange(pinCharsComplet, 0, 4);
            
            byte[] pinBytes = new byte[pinChars.length];
            for (int i = 0; i < pinChars.length; i++)
                pinBytes[i] = (byte) pinChars[i];
            ////////////
            ResponseAPDU response = channel.transmit(new CommandAPDU(0x00, 0x20, 0x00, 0x00, pinBytes));

            if (response.getSW() == 0x9000) {
                log("Authentification reussie");
                pinField.setText("");
            } else if ((response.getSW() & 0xFF00) == 0x6300) {
                int tries = response.getSW() & 0xFF;
                if (tries > 0) {
                    log("PIN incorrecte (Tentative restante: " + tries + ")");
                } else {
                    disableUIForBlockedCard();
                }
                pinField.setText("");
            }

        } catch (CardException ex) {
            log("Carte deconnecté / APDU error: " + ex.getMessage());
        }

        SwingUtilities.invokeLater(() -> pinField.requestFocusInWindow());
    }

    private static void log(String msg) {
        statusLabel.setText(msg);
        if (msg.contains("reussie")) statusLabel.setForeground(new Color(0, 150, 0));
        else if (msg.contains("incorrecte") || msg.contains("error")) statusLabel.setForeground(Color.RED);
        else statusLabel.setForeground(Color.DARK_GRAY);
    }

    private static byte[] hexStringToByteArray(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2)
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        return data;
    }

    private static void testBlockedCard() {

        try {
            CommandAPDU cmd = new CommandAPDU(0x00, 0xCA, 0x00, 0x00); 
            ResponseAPDU response = channel.transmit(cmd);

            int sw = response.getSW();

            if (sw == 0x9000) {
                byte[] data = response.getData();
                if (data.length > 0) {
                    int triesLeft = data[0] & 0xFF;
                    if (triesLeft == 0) {
                        disableUIForBlockedCard();
                    }
                }
            } 
            else if (sw == 0x6983) {
                disableUIForBlockedCard();
            }

        } catch (CardException e1) {
            e1.printStackTrace();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PinGUI().setVisible(true));
    }
}
