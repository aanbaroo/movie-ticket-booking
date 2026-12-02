import java.io.*;
import java.net.*;
import java.sql.*;

public class MovieServer {
    public static void main(String[] args) throws IOException, SQLException {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:movies.db");
                ServerSocket server = new ServerSocket(5050)) {
            setupDatabase(db);
            System.out.println("Movie server is running on port 5050.");

            while (true) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(3000);
                    handleRequest(db, client);
                } catch (IOException | SQLException error) {
                    System.out.println(error.getMessage());
                }
            }
        }
    }

    private static void setupDatabase(Connection db) throws SQLException {
        try (Statement sql = db.createStatement()) {
            sql.execute("PRAGMA foreign_keys = ON");
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS movies (
                        id INTEGER PRIMARY KEY,
                        title TEXT NOT NULL UNIQUE
                    )
                    """);
            sql.execute("""
                    INSERT OR IGNORE INTO movies (title) VALUES
                    ('Inside Out 2'), ('Wicked'), ('Moana 2'), ('The Wild Robot')
                    """);
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS showtimes (
                        movie_id INTEGER NOT NULL REFERENCES movies(id),
                        show_time TEXT NOT NULL,
                        PRIMARY KEY (movie_id, show_time)
                    )
                    """);
            sql.execute("""
                    WITH times(time) AS (VALUES ('1:00 PM'), ('4:30 PM'), ('7:00 PM'))
                    INSERT OR IGNORE INTO showtimes (movie_id, show_time)
                    SELECT id, time FROM movies CROSS JOIN times
                    """);
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS showtime_seats (
                        movie_id INTEGER NOT NULL,
                        show_time TEXT NOT NULL,
                        seat_label TEXT NOT NULL,
                        is_booked INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY (movie_id, show_time, seat_label),
                        FOREIGN KEY (movie_id, show_time)
                            REFERENCES showtimes(movie_id, show_time)
                    )
                    """);
            sql.execute("""
                    WITH seats(label) AS (
                        VALUES ('A1'), ('A2'), ('A3'), ('A4'),
                               ('B1'), ('B2'), ('B3'), ('B4'),
                               ('C1'), ('C2'), ('C3'), ('C4')
                    )
                    INSERT OR IGNORE INTO showtime_seats
                        (movie_id, show_time, seat_label, is_booked)
                    SELECT movie_id, show_time, label, label IN ('A2', 'B3')
                    FROM showtimes CROSS JOIN seats
                    """);
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS
                        bookings (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            movie_id INTEGER NOT NULL,
                            show_time TEXT NOT NULL, seat_label TEXT NOT NULL, confirmation_num TEXT NOT NULL UNIQUE,
                            UNIQUE(movie_id, show_time, seat_label),
                            FOREIGN KEY (movie_id, show_time, seat_label)
                            REFERENCES showtime_seats(movie_id, show_time, seat_label)
                        )
                    """);
        }
    }

    private static void handleRequest(Connection db, Socket client)
            throws IOException, SQLException {
        BufferedReader input = new BufferedReader(
                new InputStreamReader(client.getInputStream()));
        PrintWriter output = new PrintWriter(client.getOutputStream(), true);
        String request = input.readLine();

        if ("PING".equals(request)) {
            output.println("PONG");
        } else if ("LIST_MOVIES".equals(request)) {
            sendList(db, output, "MOVIES", "SELECT title FROM movies ORDER BY id");
        } else if ("LIST_SHOWTIMES".equals(request)) {
            sendList(db, output, "SHOWTIMES", """
                    SELECT show_time FROM showtimes
                    JOIN movies ON movies.id = showtimes.movie_id
                    WHERE movies.title = ? ORDER BY show_time
                    """, input.readLine());
        } else if ("LIST_SEATS".equals(request)) {
            sendList(db, output, "SEATS", """
                    SELECT seat_label || ':' || is_booked FROM showtime_seats
                    JOIN movies ON movies.id = showtime_seats.movie_id
                    WHERE movies.title = ? AND show_time = ?
                    ORDER BY seat_label
                    """, input.readLine(), input.readLine());
        } else if("BOOK_SEAT".equals(request)) {
                String movie = input.readLine();
                String showtime = input.readLine();
                String seat = input.readLine();

                bookSeat(db, output, movie, showtime, seat);
        } else {
            output.println("Unknown request");
        }
    }

    private static void bookSeat(Connection db, PrintWriter output, String movie, String showtime, String seat)
        throws SQLException{
            if (movie == null || showtime == null || seat == null) {
                output.println("Error | unable to book.");
                return;
            } 

            String locateSeat = """ 
                SELECT s.is_booked FROM showtime_seats s 
                JOIN movies m ON m.id = s.movie_id
                    WHERE m.title = ?
                        AND s.show_time = ? AND s.seat_label = ?
            """;

            try (PreparedStatement sql = db.prepareStatement(locateSeat)) {
                
                sql.setString(1, movie);
                sql.setString(2, showtime);
                sql.setString(3, seat);

                try (ResultSet res = sql.executeQuery()) {

                    if (!res.next()) {
                        output.println("ERROR|Seat not found.");
                        return;
                    }

                    if (res.getInt("is_booked") == 1) {
                        output.println("ERROR|Someone has already booked this seat!");
                        return;
                    }
                }
            }

            String confirmationNum = "BK-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            db.setAutoCommit(false);

            try {
                String updateSeat = """
                    UPDATE showtime_seats
                    SET is_booked = 1
                    WHERE movie_id = (
                        SELECT id FROM movies WHERE title = ?
                    )
                        AND show_time = ? AND seat_label = ? AND is_booked = 0
                """;
                try (PreparedStatement sql = db.prepareStatement(updateSeat)) {
                    sql.setString(1, movie);
                    sql.setString(2, showtime);
                    sql.setString(3, seat);

                    if (sql.executeUpdate() != 1) {
                        db.rollback();
                        output.println("ERROR|The seat is unavailable.");
                        return;
                    }
                }

                String saveBooking = """
                    INSERT INTO bookings (movie_id, show_time, seat_label, confirmation_num)
                    SELECT id, ?, ?, ? 
                    FROM movies  WHERE title = ?
                """;

                try (PreparedStatement sql = db.prepareStatement(saveBooking)) {

                    sql.setString(1, showtime);
                    sql.setString(2, seat);
                    sql.setString(3, confirmationNum);
                    sql.setString(4, movie);

                if (sql.executeUpdate() != 1) {
                        throw new SQLException("Booking could not be saved");
                    }
                }

                db.commit();
                output.println("SUCCESS|" + confirmationNum);

            } catch (SQLException e) {
                db.rollback();
                System.out.println("Booking error: " + e.getMessage());
                output.println("ERROR|Count not save booking.");
            } finally {
                db.setAutoCommit(true);
            }
        }

    private static void sendList(Connection db, PrintWriter output, String header,
            String query, String... values) throws SQLException {
        try (PreparedStatement sql = db.prepareStatement(query)) {
            for (int i = 0; i < values.length; i++) {
                sql.setString(i + 1, values[i]);
            }

            try (ResultSet rows = sql.executeQuery()) {
                output.println(header);
                while (rows.next()) {
                    output.println(rows.getString(1));
                }
                output.println("END");
            }
        }
    }
}