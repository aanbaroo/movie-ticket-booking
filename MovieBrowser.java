import java.awt.BorderLayout;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

public class MovieBrowser {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(MovieBrowser::showWindow);
    }

    private static void showWindow() {
        DefaultListModel<String> movies = new DefaultListModel<>();
        JButton loadButton = new JButton("Load Movies");
        JLabel status = new JLabel("Click Load Movies to begin");

        loadButton.addActionListener(event -> {
            loadButton.setEnabled(false);
            status.setText("Loading...");

            new Thread(() -> {
                try {
                    List<String> titles = loadMovies();

                    SwingUtilities.invokeLater(() -> {
                        movies.clear();
                        for (String title : titles) {
                            movies.addElement(title);
                        }
                        status.setText("Loaded " + movies.size() + " movies from SQLite");
                        loadButton.setEnabled(true);
                    });
                } catch (IOException error) {
                    SwingUtilities.invokeLater(() -> {
                        status.setText("Could not load movies. Check the server.");
                        loadButton.setEnabled(true);
                    });
                }
            }).start();
        });

        JPanel bottom = new JPanel();
        bottom.add(loadButton);
        bottom.add(status);

        JFrame window = new JFrame("Movie Ticket Booking");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.add(new JScrollPane(new JList<>(movies)), BorderLayout.CENTER);
        window.add(bottom, BorderLayout.SOUTH);
        window.setSize(500, 250);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private static List<String> loadMovies() throws IOException {
        List<String> titles = new ArrayList<>();

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
            socket.setSoTimeout(3000);

            PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

            output.println("LIST_MOVIES");

            if (!"MOVIES".equals(input.readLine())) {
                throw new IOException("Expected a movie list");
            }

            String line = input.readLine();
            while (line != null && !"END".equals(line)) {
                titles.add(line);
                line = input.readLine();
            }

            if (line == null) {
                throw new IOException("The movie list was incomplete");
            }
        }

        return titles;
    }
}