package com.example.javacard;

import javacard.framework.*;

public class PinApplet extends Applet {

    // PIN maximum 4 chiffres
    private static final byte PIN_LENGTH = 4;
    private static final byte MAX_ATTEMPTS = 5;

    private OwnerPIN pin;
    private boolean blocked = false;

    protected PinApplet(byte[] bArray, short bOffset, byte bLength) {
        // Creation du PIN
        pin = new OwnerPIN(MAX_ATTEMPTS, PIN_LENGTH);
        // PIN par defaut (defaultPin = "1111")
        byte[] defaultPin = { '1', '1', '1', '1' };
        pin.update(defaultPin, (short)0, PIN_LENGTH);
        register();
    }

    public static void install(byte[] bArray, short bOffset, byte bLength) {
        new PinApplet(bArray, bOffset, bLength);
    }

    public void process(APDU apdu) {
        byte[] buffer = apdu.getBuffer();

        if (selectingApplet()) {
            return;
        }

        if (blocked) {
            ISOException.throwIt((short)0x6983); // Carte bloquee
        }

        // On attend un APDU: CLA 0x00, INS 0x20 (vérification PIN)
        if (buffer[ISO7816.OFFSET_CLA] == 0x00 &&
            buffer[ISO7816.OFFSET_INS] == 0x20) {

            short bytesRead = apdu.setIncomingAndReceive();
            boolean validated = pin.check(buffer, ISO7816.OFFSET_CDATA, (byte) bytesRead);

            if (validated) {
                apdu.setOutgoing();
                apdu.setOutgoingLength((short)1);
                buffer[0] = pin.getTriesRemaining(); // tentatives restantes
                apdu.sendBytes((short)0, (short)1);
            } else {
            	// Echec avec X tentatives restantes.
                if (pin.getTriesRemaining() == 0) blocked = true;
                ISOException.throwIt((short) ((short)0x6300 | pin.getTriesRemaining()));
            }
        } else {
            ISOException.throwIt(ISO7816.SW_INS_NOT_SUPPORTED);
        }
    }
}
