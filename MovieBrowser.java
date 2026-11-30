import java.awt.BorderLayout;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;

public class MovieBrowser {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(MovieBrowser::showWindow);
    }

    private static void showWindow() {
        JFrame window = new JFrame("Movie Ticket Booking");
        DefaultListModel<String> movies = new DefaultListModel<>();
        JList<String> movieList = new JList<>(movies);
        movieList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton load = new JButton("Load Movies");
        JButton show = new JButton("Show Times");
        JLabel status = new JLabel("Click Load Movies to begin");

        load.addActionListener(event -> {
            status.setText("Loading movies...");
            fetch("LIST_MOVIES", "MOVIES", status, titles -> {
                movies.clear();
                titles.forEach(movies::addElement);
                status.setText("Loaded " + titles.size() + " movies from SQLite");
            });
        });

        show.addActionListener(event -> {
            String title = movieList.getSelectedValue();
            if (title == null) {
                status.setText("Select a movie first.");
                return;
            }

            status.setText("Loading showtimes...");
            fetch("LIST_SHOWTIMES\n" + title, "SHOWTIMES", status, times -> {
                status.setText("Showtimes loaded.");
                String message = times.isEmpty()
                        ? "No showtimes available."
                        : String.join("\n", times);
                JOptionPane.showMessageDialog(window, message,
                        "Showtimes for " + title, JOptionPane.INFORMATION_MESSAGE);
            });
        });

        JPanel bottom = new JPanel();
        bottom.add(load);
        bottom.add(show);
        bottom.add(status);

        window.add(new JScrollPane(movieList), BorderLayout.CENTER);
        window.add(bottom, BorderLayout.SOUTH);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setSize(600, 280);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private static void fetch(String request, String header, JLabel status,
                              Consumer<List<String>> showResult) {
        new Thread(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                socket.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader input = new BufferedReader(
                        new InputStreamReader(socket.getInputStream()));
                output.println(request);

                if (!header.equals(input.readLine())) {
                    throw new IOException("Unexpected server reply");
                }

                List<String> results = new ArrayList<>();
                String line;
                while ((line = input.readLine()) != null && !"END".equals(line)) {
                    results.add(line);
                }
                if (line == null) {
                    throw new IOException("Incomplete server reply");
                }

                SwingUtilities.invokeLater(() -> showResult.accept(results));
            } catch (IOException error) {
                SwingUtilities.invokeLater(() -> status.setText("Could not load data."));
            }
        }).start();
    }
}