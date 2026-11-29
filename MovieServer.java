import java.io.*;
import java.net.*;
import java.sql.*;

public class MovieServer {
    public static void main(String[] args) throws IOException, SQLException {
        try (Connection database = DriverManager.getConnection("jdbc:sqlite:movies.db");
             Statement sql = database.createStatement()) {

            sql.executeUpdate("CREATE TABLE IF NOT EXISTS movies "
                    + "(id INTEGER PRIMARY KEY, title TEXT NOT NULL UNIQUE)");

            sql.executeUpdate("INSERT OR IGNORE INTO movies (title) VALUES "
                    + "('Inside Out 2'), ('Wicked'), ('Moana 2'), ('The Wild Robot')");

            try (ServerSocket server = new ServerSocket(5050)) {
                System.out.println("Movie server is running on port 5050.");

                while (true) {
                    try (Socket client = server.accept()) {
                        client.setSoTimeout(3000);

                        BufferedReader input = new BufferedReader(
                                new InputStreamReader(client.getInputStream()));
                        PrintWriter output = new PrintWriter(client.getOutputStream(), true);
                        String request = input.readLine();

                        if ("PING".equals(request)) {
                            output.println("PONG");
                        } else if ("LIST_MOVIES".equals(request)) {
                            try (ResultSet movies =
                                         sql.executeQuery("SELECT title FROM movies ORDER BY id")) {
                                output.println("MOVIES");
                                while (movies.next()) {
                                    output.println(movies.getString("title"));
                                }
                                output.println("END");
                            }
                        } else {
                            output.println("Unknown request");
                        }
                    } catch (IOException | SQLException error) {
                        System.out.println(error.getMessage());
                    }
                }
            }
        }
    }
}