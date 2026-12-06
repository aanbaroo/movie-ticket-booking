import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.swing.*;

// Formatted document with extenstion !!! - Ayah
// comments are added by me to help organize code and thoughts, not added by ai (dont remove please) - Ayah

// main public class
public class MovieBrowser {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(MovieBrowser::showWindow);
    }

    // **METHODS**

    // create and show main ticket booking window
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

        // cancel booking button
        JButton cancel = new JButton("Cancel Booking");

        cancel.addActionListener(event -> {
            String confirmCode = JOptionPane.showInputDialog(window,
                    "Enter the confirmation number for the booking you want to cancel: ", "Cancel Booking",
                    JOptionPane.QUESTION_MESSAGE);

            if (confirmCode == null) {
                return;
            } else if (confirmCode.isBlank()) {
                JOptionPane.showMessageDialog(window, "Please enter a confirmation code.", "Invalid input.",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
            cancelBooking(window, confirmCode.trim(), status);
        });

        JPanel bottom = new JPanel();
        bottom.add(load);
        bottom.add(show);
        bottom.add(cancel);
        bottom.add(status);

        window.add(new JScrollPane(movieList), BorderLayout.CENTER);
        window.add(bottom, BorderLayout.SOUTH);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setSize(600, 280);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    // method to diaplay the seats within the window
    private static void showSeats(JFrame window, String movie, String showtime, List<String> seats, JLabel status) {

        // atomic boolean to prevent refreshes from overlapping + ui seat refreshing -
        // chatgpt
        Map<String, JToggleButton> seatButtons = new HashMap<>();
        AtomicBoolean refreshing = new AtomicBoolean(false);
        JPanel grid = new JPanel(new GridLayout(0, 4, 6, 6));
        JLabel selected = new JLabel("Select an available seat.");
        List<String> selectedSeatsArr = new ArrayList<>();

        // to create the seat buttons
        for (String seat : seats) {
            String[] parts = seat.split(":", 2);
            String label = parts[0];
            boolean booked = "1".equals(parts[1]);

            // ternary operator > switch
            JToggleButton button = new JToggleButton(booked ? "(X)" : label);
            seatButtons.put(label, button);
            button.setEnabled(!booked);

            button.addActionListener(event -> {
                if (button.isSelected()) {
                    selectedSeatsArr.add(label);
                } else {
                    selectedSeatsArr.remove(label);
                }

                selected.setText(selectedSeatsArr.isEmpty() ? "Select an available seat"
                        : "Selected seat(s): " + String.join(", ", selectedSeatsArr));
            });

            grid.add(button);
        }

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(grid, BorderLayout.CENTER);
        panel.add(selected, BorderLayout.SOUTH);

        // refresh timer (every 1 second)
        Timer refreshTimer = new Timer(1000, event -> {
            if (!refreshing.compareAndSet(false, true)) {
                return;
            }

            String req = "LIST_SEATS\n" + movie + "\n" + showtime;

            new Thread(() -> {
                try (Socket s = new Socket()) {
                    s.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                    s.setSoTimeout(3000);

                    PrintWriter output = new PrintWriter(s.getOutputStream(), true);
                    BufferedReader input = new BufferedReader(new InputStreamReader(s.getInputStream()));

                    output.println(req);

                    if (!"SEATS".equals(input.readLine())) {
                        throw new IOException("Unexpected server respone");
                    }

                    List<String> updatedSeatsArr = new ArrayList<>();
                    String line;

                    while ((line = input.readLine()) != null && !"END".equals(line)) {
                        updatedSeatsArr.add(line);
                    }

                    if (line == null) {
                        throw new IOException("Incomplete response");
                    }

                    SwingUtilities.invokeLater(() -> {

                        // using dialog visibility instead since refreshTimer cant be referenced during
                        // intialization
                        if (!panel.isShowing()) {
                            refreshing.set(false);
                            return;
                        }

                        for (String seatData : updatedSeatsArr) {
                            String[] parts = seatData.split(":", 2);
                            String label = parts[0];
                            boolean isBooked = "1".equals(parts[1]);

                            JToggleButton button = seatButtons.get(label);

                            if (button != null) {

                                boolean wasEnabled = button.isEnabled();

                                if (wasEnabled != !isBooked) {
                                    button.setEnabled(!isBooked);

                                    if (isBooked) {
                                        button.setSelected(false);
                                        selectedSeatsArr.remove(label);
                                        button.setText("(X)");
                                    } else {
                                        button.setText(label);
                                    }
                                }
                            }
                        }

                        // using ternary operators for conditional rendering
                        selected.setText(selectedSeatsArr.isEmpty() ? "Select an available seat."
                                : "Selected seat(s): " + String.join(", ", selectedSeatsArr));
                        refreshing.set(false);
                    });
                } catch (IOException error) {
                    refreshing.set(false);
                }
            }).start();
        });

        refreshTimer.start();

        int choice = JOptionPane.showOptionDialog(
                window, panel, "Book Ticket: " + movie + " - " + showtime,
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, new Object[] { "Book Seat", "Cancel" }, "Book Seat");

        refreshTimer.stop();

        if (choice == 0) {

            if (selectedSeatsArr.isEmpty()) {
                JOptionPane.showMessageDialog(window, "You need to first choose a seat.");
                return;
            }

            String request = "BOOK_SEATS\n" + movie + "\n" + showtime + "\n" + String.join(",", selectedSeatsArr);
            bookTicket(window, request, status, movie, showtime, String.join(", ", selectedSeatsArr));

        }
    }

    // method for booking tickets
    private static void bookTicket(JFrame window, String request, JLabel status, String movie, String showtime,
            String seat) {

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
                        status.setText("Booking successful! Enjoy your movie!");

                        String bookingStr = "Booking Successful!\n\n"
                                + "Movie: " + movie + "\n"
                                + "Showtime: " + showtime + "\n"
                                + "Seat(s): " + seat + "\n"
                                + "Confirmation: " + confirmation;

                        Object[] options = { "Copy Confirmation Code", "Close" };

                        int choice = JOptionPane.showOptionDialog(
                                window,
                                bookingStr,
                                "Booking Confirmation",
                                JOptionPane.DEFAULT_OPTION,
                                JOptionPane.INFORMATION_MESSAGE,
                                null,
                                options,
                                options[0]);

                        if ( choice == 0) {
                            StringSelection sel = new StringSelection(confirmation);
                            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, null);

                            status.setText("Code copied to clipboard!");
                            
                            String text = "Confirmation code copied to clipboard!\n" + confirmation;

                            JOptionPane.showMessageDialog(window, text);
                        }
                    } else {
                        status.setText("Something went wrong with the booking.");
                        JOptionPane.showMessageDialog(window,
                                response.startsWith("ERROR|") ? response.substring(6) : response);
                    }
                });

            } catch (IOException error) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Could not complete booking.");
                    JOptionPane.showMessageDialog(window, "Connection error: " + error.getMessage());
                });
            }
        }).start();
    }

    // method to cancel booking with confirmation code

    private static void cancelBooking(JFrame window, String confirmCode, JLabel status) {
        status.setText("Cancelling booking..");

        new Thread(() -> {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
                s.setSoTimeout(3000);

                PrintWriter output = new PrintWriter(s.getOutputStream(), true);
                BufferedReader input = new BufferedReader(new InputStreamReader(s.getInputStream()));

                output.println("CANCEL_BOOKING");
                output.println(confirmCode);

                String res = input.readLine();

                if ( res == null) {
                    throw new IOException("No response");
                }

                SwingUtilities.invokeLater(() -> {
                    if ( res.startsWith("SUCCESS|") ) {
                        status.setText("Booking has been successfully cancelled!");

                        String cancelBKStr = "Your booking has been successfully cancelled!\n\n" + "Confirmation Code: " + confirmCode + "\n";

                        JOptionPane.showMessageDialog(window, cancelBKStr + "Your seats have been released", "Cancellation success!", JOptionPane.INFORMATION_MESSAGE);
                    
                    } else {
                        String message = res.startsWith("ERROR|") ? res.substring(6) : "Error with booking cancellation.";
                        status.setText("Booking cancellation failed.");

                        JOptionPane.showMessageDialog(window, message, "Cancellation failed!", JOptionPane.ERROR_MESSAGE);
                    }
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Cannot connect to server!");
                    JOptionPane.showMessageDialog(null, "The server is unavaible, please try again later.",
                            "Connection error", JOptionPane.ERROR_MESSAGE);
                });
            }
        }).start();
    }

    // method to fetch requests and show responses from server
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

            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Cannot connect to server!");
                    JOptionPane.showMessageDialog(null, "The server is unavaible, please try again later.",
                            "ERROR_MESSAGE", JOptionPane.ERROR_MESSAGE);
                });
            }
        }).start();
    }
}