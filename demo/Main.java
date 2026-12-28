package demo;

import controller.GameController;
import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import view.GamePanel;
import view.MenuPanel;
import view.StatsPanel;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Parkı Temizle!");
            CardLayout cardLayout = new CardLayout();
            JPanel cards = new JPanel(cardLayout);
            cards.setPreferredSize(new Dimension(GamePanel.WIDTH, GamePanel.HEIGHT));

            MenuPanel menu = new MenuPanel();
            StatsPanel stats = new StatsPanel();
            GamePanel game = new GamePanel();

            cards.add(menu, "menu");
            cards.add(game, "game");
            cards.add(stats, "stats");

            new GameController(cards, cardLayout, menu, stats, game);

            frame.add(cards);
            frame.pack();
            frame.setResizable(false);
            frame.setLocationRelativeTo(null);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            cardLayout.show(cards, "menu");
            frame.setVisible(true);
        });
    }
}
