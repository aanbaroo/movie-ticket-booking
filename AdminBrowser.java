
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class AdminBrowser {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(AdminBrowser::showWindow);
    }

    private static void showWindow() {
        JFrame window = new JFrame("Movie Ticket Booking - Admin");

        JLabel title = new JLabel("Admin Dashboard");
        JLabel status = new JLabel("Click Refresh to load data.");
        JButton refresh = new JButton("Refresh");
        JButton add = new JButton("Add Movie / Showtime");

        DefaultTableModel bookingsModel = new DefaultTableModel(
                new String[] {
                        "Movie", "Showtime", "Seats", "Confirmation Code"
                }, 0) {

            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        DefaultTableModel showtimesModel = new DefaultTableModel(
                new String[] { "Movie", "Showtime" }, 0) {

            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        JTable bookingsTable = new JTable(bookingsModel);
        JTable showtimesTable = new JTable(showtimesModel);

        bookingsTable.setRowHeight(25);
        showtimesTable.setRowHeight(25);

        JPanel bookingsPanel = new JPanel(new BorderLayout(0, 5));
        bookingsPanel.add(new JLabel("Active Bookings"), BorderLayout.NORTH);
        bookingsPanel.add(new JScrollPane(bookingsTable), BorderLayout.CENTER);

        JPanel showtimesPanel = new JPanel(new BorderLayout(0, 5));
        showtimesPanel.add(new JLabel("Movies and Showtimes"), BorderLayout.NORTH);
        showtimesPanel.add(new JScrollPane(showtimesTable), BorderLayout.CENTER);

        JPanel tables = new JPanel(new GridLayout(2, 1, 10, 10));
        tables.add(bookingsPanel);
        tables.add(showtimesPanel);

        JPanel top = new JPanel(new BorderLayout());
        top.add(title, BorderLayout.WEST);

        JPanel buttons = new JPanel();
        buttons.add(add);
        buttons.add(refresh);
        top.add(buttons, BorderLayout.EAST);

        refresh.addActionListener(event -> {
            loadAdminInfo(bookingsModel, showtimesModel, status);
        });

        add.addActionListener(event -> {
            String movie = JOptionPane.showInputDialog(window, "Enter movie title:");

            if (movie == null || movie.isBlank()) {
                return;
            }

            String time = JOptionPane.showInputDialog(window,
                    "Enter showtime (example: 6:00 PM):");

            if (time == null || time.isBlank()) {
                return;
            }

            addShowtime(window, movie.trim(), time.trim(),
                    bookingsModel, showtimesModel, status);
        });

        window.add(top, BorderLayout.NORTH);
        window.add(tables, BorderLayout.CENTER);
        window.add(status, BorderLayout.SOUTH);

        window.setSize(800, 550);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setLocationRelativeTo(null);
        window.setVisible(true);

        loadAdminInfo(bookingsModel, showtimesModel, status);
    }

    private static void loadAdminInfo(
            DefaultTableModel bookingsModel,
            DefaultTableModel showtimesModel,
            JLabel status) {

        status.setText("Loading..");

        new Thread(() -> {
            try {
                List<String> bookings = fetchData("ADMIN_BOOKINGS", "BOOKINGS");

                List<String> showtimes = fetchData("ADMIN_SHOWTIMES", "SHOWTIMES");

                SwingUtilities.invokeLater(() -> {
                    bookingsModel.setRowCount(0);
                    showtimesModel.setRowCount(0);

                    for (String booking : bookings) {
                        String[] parts = booking.split("\\|", -1);

                        if (parts.length == 4) {
                            bookingsModel.addRow(parts);
                        }
                    }

                    for (String showtime : showtimes) {
                        String[] parts = showtime.split("\\|", -1);

                        if (parts.length == 2) {
                            showtimesModel.addRow(parts);
                        }
                    }

                    status.setText("Active bookings: " + bookingsModel.getRowCount()
                            + " | Showtimes: " + showtimesModel.getRowCount());
                });

            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Could not load admin info.");

                    JOptionPane.showMessageDialog(
                            null,
                            "Cannot connect to the server.\n"
                                    + e.getMessage(),
                            "Connection Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                });
            }
        }).start();
    }

    // Send the new movie and showtime to the server
    private static void addShowtime(JFrame window, String movie, String time,
                                    DefaultTableModel bookingsModel, DefaultTableModel showtimesModel,
                                    JLabel status) {

        status.setText("Saving showtime...");

        new Thread(() -> {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                s.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(s.getOutputStream(), true);

                BufferedReader input = new BufferedReader(
                        new InputStreamReader(s.getInputStream()));

                output.println("ADD_SHOWTIME");
                output.println(movie);
                output.println(time);

                String response = input.readLine();

                SwingUtilities.invokeLater(() -> {
                    if (response != null && response.startsWith("SUCCESS|")) {
                        JOptionPane.showMessageDialog(window, "Showtime added!");
                        loadAdminInfo(bookingsModel, showtimesModel, status);
                    } else {
                        status.setText("Could not save showtime.");

                        JOptionPane.showMessageDialog(window,
                                response == null ? "No server response."
                                        : response.replaceFirst("^ERROR[|]", ""));
                    }
                });

            } catch (IOException e) {
                SwingUtilities.invokeLater(() ->
                        status.setText("Could not connect to server."));
            }
        }).start();
    }

    private static List<String> fetchData(
            String request,
            String expectedHeader) throws IOException {

        try (Socket s = new Socket()) {
            s.connect(
                    new InetSocketAddress("127.0.0.1", 5050),
                    3000
            );

            s.setSoTimeout(3000);

            PrintWriter output = new PrintWriter(
                    s.getOutputStream(), true
            );

            BufferedReader input = new BufferedReader(
                    new InputStreamReader(s.getInputStream())
            );

            output.println(request);

            String header = input.readLine();

            if (!expectedHeader.equals(header)) {
                throw new IOException(
                        "Unexpected server response: " + header
                );
            }

            List<String> res = new ArrayList<>();

            String line;

            while ((line = input.readLine()) != null && !"END".equals(line)) {
                res.add(line);
            }

            if (line == null) {
                throw new IOException("Incomplete server response");
            }

            return res;
        }
    }
}
