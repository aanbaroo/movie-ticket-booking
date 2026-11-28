import javax.swing.*;

public class MovieBrowser {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            String[] movies = {"Inside Out 2", "Wicked", "Moana 2", "The Wild Robot"};

            JFrame window = new JFrame("Movie Ticket Booking");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.add(new JScrollPane(new JList<>(movies)));
            window.setSize(400, 250);
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}