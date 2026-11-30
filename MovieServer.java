import java.io.*;
import java.net.*;
import java.sql.*;

public class MovieServer {
    public static void main(String[] args) throws IOException, SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:movies.db");
             Statement sql = db.createStatement()) {

            sql.executeUpdate("PRAGMA foreign_keys = ON");
            sql.executeUpdate("CREATE TABLE IF NOT EXISTS movies "
                    + "(id INTEGER PRIMARY KEY, title TEXT NOT NULL UNIQUE)");
            sql.executeUpdate("INSERT OR IGNORE INTO movies (title) VALUES "
                    + "('Inside Out 2'), ('Wicked'), ('Moana 2'), ('The Wild Robot')");

            sql.executeUpdate("CREATE TABLE IF NOT EXISTS showtimes ("
                    + "movie_id INTEGER NOT NULL REFERENCES movies(id), "
                    + "show_time TEXT NOT NULL, PRIMARY KEY (movie_id, show_time))");
            sql.executeUpdate("INSERT OR IGNORE INTO showtimes (movie_id, show_time) "
                    + "SELECT id, '1:00 PM' FROM movies "
                    + "UNION ALL SELECT id, '4:30 PM' FROM movies "
                    + "UNION ALL SELECT id, '7:00 PM' FROM movies");

            try (ServerSocket server = new ServerSocket(5050)) {
                System.out.println("Movie server is running on port 5050.");

                while (true) {
                    try (Socket client = server.accept()) {
                        client.setSoTimeout(3000);
                        serveClient(client, db);
                    } catch (IOException | SQLException error) {
                        System.out.println(error.getMessage());
                    }
                }
            }
        }
    }

    private static void serveClient(Socket client, Connection db)
            throws IOException, SQLException {
        BufferedReader input = new BufferedReader(
                new InputStreamReader(client.getInputStream()));
        PrintWriter output = new PrintWriter(client.getOutputStream(), true);
        String request = input.readLine();

        if ("PING".equals(request)) {
            output.println("PONG");
        } else if ("LIST_MOVIES".equals(request)) {
            try (Statement sql = db.createStatement();
                 ResultSet rows = sql.executeQuery("SELECT title FROM movies ORDER BY id")) {
                sendList(output, "MOVIES", rows);
            }
        } else if ("LIST_SHOWTIMES".equals(request)) {
            String query = "SELECT show_time FROM showtimes JOIN movies "
                    + "ON showtimes.movie_id = movies.id "
                    + "WHERE movies.title = ? ORDER BY show_time";

            try (PreparedStatement sql = db.prepareStatement(query)) {
                sql.setString(1, input.readLine());
                try (ResultSet rows = sql.executeQuery()) {
                    sendList(output, "SHOWTIMES", rows);
                }
            }
        } else {
            output.println("Unknown request");
        }
    }

    private static void sendList(PrintWriter output, String header, ResultSet rows)
            throws SQLException {
        output.println(header);
        while (rows.next()) {
            output.println(rows.getString(1));
        }
        output.println("END");
    }
}