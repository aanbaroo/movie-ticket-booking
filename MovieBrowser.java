import java.awt.BorderLayout;
import java.io.*;
import java.net.*;
import javax.swing.*;

public class MovieBrowser {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(MovieBrowser::showWindow);
    }

    private static void showWindow() {
        String[] movies = {"Inside Out 2", "Wicked", "Moana 2", "The Wild Robot"};

        JFrame window = new JFrame("Movie Ticket Booking");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.add(new JScrollPane(new JList<>(movies)), BorderLayout.CENTER);

        JButton connectButton = new JButton("Connect to Server");
        JLabel status = new JLabel("Not connected");

        connectButton.addActionListener(event -> {
            connectButton.setEnabled(false);
            status.setText("Connecting...");

            // Check the server in the background so the window stays responsive.
            new Thread(() -> {
                String message = checkServer();
                SwingUtilities.invokeLater(() -> {
                    status.setText(message);
                    connectButton.setEnabled(true);
                });
            }).start();
        });

        JPanel bottom = new JPanel();
        bottom.add(connectButton);
        bottom.add(status);
        window.add(bottom, BorderLayout.SOUTH);

        window.setSize(500, 250);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private static String checkServer() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", 5050), 3000);
            socket.setSoTimeout(3000);

            PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

            output.println("PING");
            String reply = input.readLine();
            if (reply == null) {
                return "The server did not reply.";
            }
            return "Server responded: " + reply;
        } catch (IOException error) {
            return "Could not connect to the server.";
        }
    }
}