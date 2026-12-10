
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;

public class AdminBrowser {

    public static void main(String[] args) {
        FlatMacDarkLaf.setup();
        SwingUtilities.invokeLater(AdminBrowser::showWindow);
    }

    private static void showWindow() {

        JFrame window = new JFrame("Movie Ticket Booking - Admin");
        window.setSize(1000, 650);

        JLabel title = new JLabel("Admin Dashboard");
        JLabel status = new JLabel("Click Refresh to load data.");
        JButton refresh = new JButton("Refresh");
        JButton add = new JButton("Add Movie / Showtime");
        JButton remove = new JButton("Remove Movie / Showtime");

        // flatlaf button styles
        refresh.putClientProperty("JButton.buttType", "roundRect");
        add.putClientProperty("JButton.buttType", "roundRect");
        remove.putClientProperty("JButton.buttType", "roundRect");
        

        DefaultTableModel bookingsModel = new DefaultTableModel(new String[] {"Movie", "Showtime", "Seats", "Confirmation Code"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        DefaultTableModel showtimesModel = new DefaultTableModel(new String[] { "Movie", "Showtime" }, 0) {

            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        // creating tables
        JTable bookingsTable = new JTable(bookingsModel);
        JTable showtimesTable = new JTable(showtimesModel);

        // table styles

        bookingsTable.setRowHeight(32);
        showtimesTable.setRowHeight(32);

        bookingsTable.setShowGrid(false);
        showtimesTable.setShowGrid(false);

        bookingsTable.setFillsViewportHeight(true);
        showtimesTable.setFillsViewportHeight(true);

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
        buttons.add(remove);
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

            addShowtime(window, movie.trim(), time.trim(), bookingsModel, showtimesModel, status);
        });

        remove.addActionListener(event -> {

            int row = showtimesTable.getSelectedRow();

            if (row == -1) {
                JOptionPane.showMessageDialog( window, "Please select a movie/showtime from the table first.");
                return;
            }

            int modelRow = showtimesTable.convertRowIndexToModel(row);
            String movie = showtimesModel.getValueAt(modelRow, 0).toString();
            String time = showtimesModel.getValueAt(modelRow, 1).toString();

            Object[] options = {"Remove Showtime", "Remove Movie", "Cancel"};
            String messageStr = ("Selected: " + movie + " - " + time + "\n\n" + "What would you like to remove?");
            
            int choice = JOptionPane.showOptionDialog(
                window,
                messageStr,"Remove Movie / Showtime",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[2]
            );

            if (choice != 0 && choice != 1) {
                return;
            }

            boolean removeMovie = choice == 1;

            String message = removeMovie ? "Delete " + movie + " and ALL its showtimes?" : "Delete " + movie + " at " + time + "?";

            int confirm = JOptionPane.showConfirmDialog(
                window,
                message,
                "Confirm Removal",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
            );

            if (confirm == JOptionPane.YES_OPTION) {
                removeItem( window, movie, time, removeMovie, bookingsModel, showtimesModel, status);
            }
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

    private static void addShowtime(JFrame window, String movie, String time, DefaultTableModel bookingsModel, DefaultTableModel showtimesModel, JLabel status) {

        status.setText("Adding showtime.. ");

        new Thread(() -> {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                s.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(s.getOutputStream(), true);

                BufferedReader input = new BufferedReader( new InputStreamReader(s.getInputStream()));

                output.println("ADD_SHOWTIME");
                output.println(movie);
                output.println(time);

                String res = input.readLine();

                SwingUtilities.invokeLater(() -> {
                    if (res != null && res.startsWith("SUCCESS|")) {
                        JOptionPane.showMessageDialog(window, "Showtime added!");
                        loadAdminInfo(bookingsModel, showtimesModel, status);
                    } else {
                        status.setText("Could not save showtime.");
                        JOptionPane.showMessageDialog(window, res == null ? "No response from server " : res.replaceFirst("^ERROR[|]", ""));
                    }
                });

            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> status.setText("Could not connect to server."));
            }
        }).start();
    }

    // remove a movie / showtime
    private static void removeItem( JFrame window, String movie, String time, boolean removeMovie, DefaultTableModel bookingsModel, DefaultTableModel showtimesModel, JLabel status) {

        status.setText("Removing Item..");

        new Thread(() -> {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                s.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(s.getOutputStream(), true);
                BufferedReader input = new BufferedReader(new InputStreamReader(s.getInputStream()));

                output.println(removeMovie ? "REMOVE_MOVIE" : "REMOVE_SHOWTIME");
                output.println(movie);

                if (!removeMovie) {
                    output.println(time);
                }

                String res = input.readLine();

                if (res == null) {
                    throw new IOException("No response from server ");
                }

                SwingUtilities.invokeLater(() -> {
                    if (res.startsWith("SUCCESS|")) {
                        JOptionPane.showMessageDialog(
                            window,
                            res.substring(8),
                            "Removal Successful",
                            JOptionPane.INFORMATION_MESSAGE
                        );

                        loadAdminInfo(bookingsModel, showtimesModel, status);
                    } else {
                        status.setText("Failed to remove movie / showtime");

                        JOptionPane.showMessageDialog(
                            window,
                            res.startsWith("ERROR|") ? res.substring(6) : res,
                            "Failed to remove movie / showtime",
                            JOptionPane.ERROR_MESSAGE
                        );
                    }
                });

            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Cannot connect to server.");

                    JOptionPane.showMessageDialog(
                        window,
                        "Unable to contact the server.",
                        "Connection Error",
                        JOptionPane.ERROR_MESSAGE
                    );
                });
            }
        }).start();
    }

    private static List<String> fetchData(
            String req,
            String expectedHeader) throws IOException {

        try (Socket s = new Socket()) {
            s.connect( new InetSocketAddress("127.0.0.1", 5050), 3000);
            s.setSoTimeout(3000);

            PrintWriter output = new PrintWriter(s.getOutputStream(), true);
            BufferedReader input = new BufferedReader(new InputStreamReader(s.getInputStream()));

            output.println(req);

            String header = input.readLine();

            if (!expectedHeader.equals(header)) {
                throw new IOException("Unexpected server response: " + header);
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
