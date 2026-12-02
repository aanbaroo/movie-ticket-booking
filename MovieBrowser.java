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

        load.addActionListener(event -> fetch("LIST_MOVIES", "MOVIES", status, titles -> {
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
                            showSeats(window, title, time, seats, status);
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

    private static void showSeats(JFrame window, String movie, String showtime, List<String> seats, JLabel status) {
        JPanel grid = new JPanel(new GridLayout(0, 4, 6, 6));
        JLabel selected = new JLabel("Select an available seat.");
        ButtonGroup group = new ButtonGroup();
        String[] selectedSeat = { null };

        for (String seat : seats) {
            String[] parts = seat.split(":", 2);
            String label = parts[0];
            boolean booked = "1".equals(parts[1]);

            // ternary operator > switch
            JToggleButton button = new JToggleButton(booked ? label + " (Booked)" : label);

            button.setEnabled(!booked);
            button.addActionListener(event -> { selectedSeat[0] = label; selected.setText("Selected seat: " + label); });
            group.add(button);
            grid.add(button);
        }

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(grid, BorderLayout.CENTER);
        panel.add(selected, BorderLayout.SOUTH);
        int choice = JOptionPane.showOptionDialog(
                window, panel, "Book Ticket: " + movie + " - " + showtime,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                new Object[] { "Book Seat", "Cancel" }, "Book Seat");

        if ( choice == 0 ) {

            if ( selectedSeat[0] == null) {
                JOptionPane.showMessageDialog(window, "You need to first choose a seat.");
                return;
            }

            String request = "BOOK_SEAT\n" + movie + "\n" + showtime + "\n" + selectedSeat[0];
            bookTicket(window, request, status, movie, showtime, selectedSeat[0]);

        }
    }

        private static void bookTicket(JFrame window, String request,
            JLabel status, String movie, String showtime, String seat) {

        status.setText("Booking ticket...");

        new Thread(() -> {
            try (Socket socket = new Socket()) {

                socket.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                socket.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
                BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                output.println(request);

                String response = input.readLine();

                if (response == null) {
                    throw new IOException("No server response");
                }

                SwingUtilities.invokeLater(() -> {
                    if (response.startsWith("SUCCESS|")) {
                        String confirmation = response.substring(8);
                        status.setText("Booking successful!");

                        JOptionPane.showMessageDialog(
                            window,
                            "Booking Successful!\n\n"
                            + "Movie: " + movie + "\n"
                            + "Showtime: " + showtime + "\n"
                            + "Seat: " + seat + "\n"
                            + "Confirmation: " + confirmation

                        );
                    } else {
                        status.setText("Something went wrong with the booking.");
                        JOptionPane.showMessageDialog( window, response.startsWith("ERROR|") ? response.substring(6) : response );
                    }
                });

            } catch (IOException error) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Could not complete booking.");
                    JOptionPane.showMessageDialog( window, "Connection error: " + error.getMessage() );
                });
            }
        }).start();
    }

    private static void fetch(String request, String header, JLabel status, Consumer<List<String>> showResult) {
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
                    throw new IOException("Error");
                }

                List<String> results = new ArrayList<>();
                String line;
                while ((line = input.readLine()) != null && !"END".equals(line)) {
                    results.add(line);
                }
                if (line == null) {
                    throw new IOException("Error");
                }

                SwingUtilities.invokeLater(() -> showResult.accept(results));

            } catch (IOException error) {
                SwingUtilities.invokeLater(() -> status.setText("Error loading data."));
            }
        }).start();
    }
}