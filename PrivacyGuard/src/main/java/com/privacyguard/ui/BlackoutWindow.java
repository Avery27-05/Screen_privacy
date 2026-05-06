package com.privacyguard.ui;

import javax.swing.*;
import java.awt.*;

public class BlackoutWindow extends JFrame {

    public BlackoutWindow() {
        setUndecorated(true);
        setAlwaysOnTop(true);

        setExtendedState(JFrame.MAXIMIZED_BOTH);


        setBackground(Color.BLACK);
        getContentPane().setBackground(Color.BLACK);

        setFocusableWindowState(true);
        setAutoRequestFocus(true);
    }

    public void showScreen() {
        setVisible(true);
        toFront();
    }

    public void hideScreen() {
        setVisible(false);
    }
}