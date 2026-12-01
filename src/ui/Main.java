package ui;

import util.Theme;

import javax.swing.*;

/** 程序入口 */
public class Main {

    public static void main(String[] args) {
        Theme.initGlobal();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
