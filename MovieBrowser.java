import java.awt.BorderLayout;
import java.awt.GridLayout;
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

        load.addActionListener(event ->
                fetch("LIST_MOVIES", "MOVIES", status, titles -> {
                    movies.clear();
                    titles.forEach(movies::addElement);
                    status.setText("Loaded " + titles.size() + " movies from SQLite");
                }));

        show.addActionListener(event -> {
            String title = movieList.getSelectedValue();
            if (title == null) {
                status.setText("Select a movie first.");
                return;
            }

            fetch("LIST_SHOWTIMES\n" + title, "SHOWTIMES", status, times -> {
                if (times.isEmpty()) {
                    status.setText("No showtimes available.");
                    return;
                }

                status.setText("Showtimes loaded.");
                String time = (String) JOptionPane.showInputDialog(
                        window, "Choose a time for " + title, "Showtimes",
                        JOptionPane.QUESTION_MESSAGE, null, times.toArray(), times.get(0));

                if (time != null) {
                    fetch("LIST_SEATS\n" + title + "\n" + time, "SEATS", status, seats -> {
                        status.setText(seats.isEmpty() ? "No seats found." : "Seats loaded.");
                        if (!seats.isEmpty()) {
                            showSeats(window, title + " - " + time, seats);
                        }
                    });
                }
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

    private static void showSeats(JFrame window, String heading, List<String> seats) {
        JPanel grid = new JPanel(new GridLayout(0, 4, 6, 6));
        JLabel selected = new JLabel("Select an available seat.");
        ButtonGroup group = new ButtonGroup();

        for (String seat : seats) {
            String[] parts = seat.split(":", 2);
            String label = parts[0];
            boolean booked = "1".equals(parts[1]);

            JToggleButton button = new JToggleButton(booked ? label + " (Booked)" : label);
            button.setEnabled(!booked);
            button.addActionListener(event -> selected.setText("Selected seat: " + label));
            group.add(button);
            grid.add(button);
        }

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(grid, BorderLayout.CENTER);
        panel.add(selected, BorderLayout.SOUTH);
        JOptionPane.showMessageDialog(window, panel, heading, JOptionPane.PLAIN_MESSAGE);
    }

    private static void fetch(String request, String header, JLabel status,
                              Consumer<List<String>> showResult) {
        status.setText("Loading...");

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