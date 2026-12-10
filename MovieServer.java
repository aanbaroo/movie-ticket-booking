
import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// added to get rid of warnings
@SuppressWarnings("ConvertToStringSwitch")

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
                    WHERE title IN ('Inside Out 2', 'Wicked', 'Moana 2', 'The Wild Robot')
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
                            show_time TEXT NOT NULL,
                            confirmation_num TEXT NOT NULL UNIQUE,
                            FOREIGN KEY (movie_id, show_time)
                            REFERENCES showtimes(movie_id, show_time)
                        )
                    """);
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS
                        booking_seats (
                            booking_id INTEGER NOT NULL,
                            seat_label TEXT NOT NULL,
                            PRIMARY KEY (booking_id, seat_label),
                            FOREIGN KEY (booking_id)
                            REFERENCES bookings(id) ON DELETE CASCADE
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
        } else if ("BOOK_SEAT".equals(request)) {
            String movie = input.readLine();
            String showtime = input.readLine();
            String seat = input.readLine();

            bookSeat(db, output, movie, showtime, seat);
        } else if ("BOOK_SEATS".equals(request)) {
            String movie = input.readLine();
            String showtime = input.readLine();
            String seats = input.readLine();

            bookSeats(db, output, movie, showtime, seats);
        } else if ("CANCEL_BOOKING".equals(request)) {
            String confirmCode = input.readLine();
            cancelBooking(db, output, confirmCode);
        } else if ("ADMIN_BOOKINGS".equals(request)) {
            sendList(db, output, "BOOKINGS", """
                    SELECT movies.title || '|' || bookings.show_time
                    || '|' || GROUP_CONCAT(booking_seats.seat_label, ', ')
                    || '|' || bookings.confirmation_num
                    FROM bookings
                    JOIN movies ON movies.id = bookings.movie_id
                    JOIN booking_seats ON booking_seats.booking_id = bookings.id
                    GROUP BY bookings.id
                    ORDER BY bookings.id
                    """);
        } else if ("ADMIN_SHOWTIMES".equals(request)) {
            sendList(db, output, "SHOWTIMES", """
                    SELECT movies.title || '|' || show_time
                    FROM showtimes
                    JOIN movies ON movies.id = showtimes.movie_id
                    ORDER BY movies.id, show_time
                    """);
        } else if ("ADD_SHOWTIME".equals(request)) {
            addShowtime(db, output, input.readLine(), input.readLine());
        } else if ("ADMIN_BOOKINGS".equals(request)) {
            sendList(db, output, "BOOKINGS", """
                    SELECT movies.title || '|' ||
                        bookings.show_time || '|' ||
                        GROUP_CONCAT(booking_seats.seat_label, ', ') || '|' ||
                        bookings.confirmation_num
                    FROM bookings
                    JOIN movies ON movies.id = bookings.movie_id
                    JOIN booking_seats ON booking_seats.booking_id = bookings.id
                    GROUP BY bookings.id
                    ORDER BY bookings.id DESC
                    """);

        }  else if ("ADMIN_SHOWTIMES".equals(request)) {
            sendList(db, output, "SHOWTIMES", """
                    SELECT movies.title || '|' || showtimes.show_time
                    FROM showtimes
                    JOIN movies ON movies.id = showtimes.movie_id
                    ORDER BY movies.id, showtimes.show_time
                    """);
        } else if ("ADD_SHOWTIME".equals(request)) {
            String movie = input.readLine();
            String time = input.readLine();
            addShowtime(db, output, movie, time);
        } else if ("REMOVE_MOVIE".equals(request)) {
            String movie = input.readLine();
            removeMovie(db, output, movie);
            
        } else if ("REMOVE_SHOWTIME".equals(request)) {
            String movie = input.readLine();
            String time = input.readLine();
            removeShowtime(db, output, movie,time);
        } else {
            output.println("Unknown request");
        }
    }

    // method for booking one seat
    private static void bookSeat(Connection db, PrintWriter output, String movie, String showtime, String seat)
            throws SQLException {
        bookSeats(db, output, movie, showtime, seat);
    }

    // method for booking more than one seat
    private static void bookSeats(Connection db, PrintWriter output, String movie, String showtime, String seats)
            throws SQLException {

        if (movie == null || showtime == null || seats == null || movie.isBlank() || showtime.isBlank()
                || seats.isBlank()) {
            output.println("ERROR|Invalid booking request");
            return;
        }

        String[] selectedSeats = seats.split(",");
        Set<String> uniqueSeats = new HashSet<>();

        for (String seat : selectedSeats) {
            String label = seat.trim();

            if (label.isEmpty() || !uniqueSeats.add(label)) {
                output.println("ERROR|Invalid or duplicate seat selection");
                return;
            }
        }

        // confirmation code per booking, not per seat
        String confirmationNum = "BK-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        db.setAutoCommit(false);

        try {
            String saveBooking = """
                    INSERT INTO bookings (movie_id, show_time, confirmation_num)
                    SELECT id, ?, ?
                    FROM movies
                    WHERE title = ?
                    """;

            // create booking
            int bookingId;

            try (PreparedStatement sql = db.prepareStatement(saveBooking, Statement.RETURN_GENERATED_KEYS)) {

                sql.setString(1, showtime);
                sql.setString(2, confirmationNum);
                sql.setString(3, movie);

                if (sql.executeUpdate() != 1) {
                    throw new SQLException("Movie or showtime not found");
                }

                try (ResultSet keys = sql.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Could not create booking");
                    }
                    bookingId = keys.getInt(1);
                }
            }

            String updateSeat = """
                    UPDATE showtime_seats
                    SET is_booked = 1
                    WHERE movie_id = (
                        SELECT id FROM movies WHERE title = ?
                    )
                    AND show_time = ?
                    AND seat_label = ?
                    AND is_booked = 0
                    """;

            String saveSeat = """
                    INSERT INTO booking_seats (booking_id, seat_label)
                    VALUES (?, ?)
                    """;

            for (String seat : selectedSeats) {
                String label = seat.trim();

                try (PreparedStatement sql = db.prepareStatement(updateSeat)) {
                    sql.setString(1, movie);
                    sql.setString(2, showtime);
                    sql.setString(3, label);

                    if (sql.executeUpdate() != 1) {
                        db.rollback();
                        output.println("ERROR|Seat " + label + " is unavailable or does not exist");
                        return;
                    }
                }

                try (PreparedStatement sql = db.prepareStatement(saveSeat)) {
                    sql.setInt(1, bookingId);
                    sql.setString(2, label);
                    sql.executeUpdate();
                }
            }

            db.commit();
            output.println("SUCCESS|" + confirmationNum);

        } catch (SQLException e) {
            db.rollback();
            System.out.println("Booking error: " + e.getMessage());
            output.println("ERROR|Could not save booking");

        } finally {
            db.setAutoCommit(true);
        }
    }

    private static void cancelBooking(Connection db, PrintWriter output, String confirmCode) {
        if (confirmCode == null || confirmCode.isBlank()) {
            output.println("ERROR|Please enter confirmation code. (ex. BK-12345678)");
            return;
        }
        try {
            db.setAutoCommit(false);

            int bookingId;
            String movieId;
            String showtime;

            String findBooking = "SELECT id, movie_id, show_time FROM bookings WHERE confirmation_num = ?";

            try (PreparedStatement statement = db.prepareStatement(findBooking)) {

                statement.setString(1, confirmCode.trim());

                try (ResultSet res = statement.executeQuery()) {
                    if (!res.next()) {
                        db.rollback();
                        output.println("ERROR|Invalid confirmation code.");
                        return;
                    }

                    bookingId = res.getInt("id");
                    movieId = res.getString("movie_id");
                    showtime = res.getString("show_time");
                }
            }

            String releaseSeats = "UPDATE showtime_seats SET is_booked = 0 WHERE movie_id = ? AND show_time = ? AND seat_label = ?";
            String findSeats = "SELECT seat_label FROM booking_seats WHERE booking_id = ?";

            try (
                    PreparedStatement seats = db.prepareStatement(findSeats);
                    PreparedStatement update = db.prepareStatement(releaseSeats)) {
                seats.setInt(1, bookingId);

                try (ResultSet res = seats.executeQuery()) {
                    while (res.next()) {
                        update.setString(1, movieId);
                        update.setString(2, showtime);
                        update.setString(3, res.getString("seat_label"));
                        update.executeUpdate();
                    }
                }
            }

            try (PreparedStatement statement = db.prepareStatement("DELETE FROM booking_seats WHERE booking_id = ?")) {
                statement.setInt(1, bookingId);
                statement.executeUpdate();
            }

            try (PreparedStatement statement = db.prepareStatement("DELETE FROM bookings WHERE id = ?")) {
                statement.setInt(1, bookingId);
                statement.executeUpdate();
            }

            db.commit();
            output.println("SUCCESS| Booking cancelled.");

        } catch (SQLException e) {
            try {
                db.rollback();
            } catch (SQLException rollbackError) {
                rollbackError.printStackTrace();
            }

            e.printStackTrace();
            output.println("ERROR|Failed to cancel booking.");
        } finally {
            try {
                db.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    private static void addShowtime(Connection db, PrintWriter output,  String movie, String time) throws SQLException {

        if (movie == null || movie.isBlank() || movie.contains("|") || movie.strip().equals("END") || time == null || !time.matches("(1[0-2]|[1-9]):[0-5][0-9] (AM|PM)")) {
            output.println("ERROR|Enter a valid movie and showtime, such as 6:00 PM.");
            return;
        }

        movie = movie.trim();
        db.setAutoCommit(false);

        try {
            try (PreparedStatement sql = db.prepareStatement("INSERT OR IGNORE INTO movies (title) VALUES (?)")) {
                sql.setString(1, movie);
                sql.executeUpdate();
            }

            try (PreparedStatement sql = db.prepareStatement("""
                    INSERT INTO showtimes (movie_id, show_time)
                    SELECT id, ? FROM movies WHERE title = ?
                    """)) {
                sql.setString(1, time);
                sql.setString(2, movie);
                sql.executeUpdate();
            }

            try (PreparedStatement sql = db.prepareStatement("""
                    INSERT INTO showtime_seats
                    (movie_id, show_time, seat_label, is_booked)
                    SELECT id, ?, ?, 0 FROM movies WHERE title = ?
                    """)) {

                for (char row = 'A'; row <= 'C'; row++) {
                    for (int seat = 1; seat <= 4; seat++) {
                        sql.setString(1, time);
                        sql.setString(2, "" + row + seat);
                        sql.setString(3, movie);
                        sql.executeUpdate();
                    }
                }
            }

            db.commit();
            output.println("SUCCESS|Movie and showtime saved.");

        } catch (SQLException e) {
            db.rollback();
            output.println("ERROR|The showtime already exists!");
        } finally {
            db.setAutoCommit(true);
        }
    }

    // remove showtime request
    private static void removeShowtime(Connection db, PrintWriter output, String movie, String time) {

        if (movie == null || time == null || movie.isBlank() || time.isBlank()) {
            output.println("ERROR|Invalid movie or showtime.");
            return;
        }

        try {

            db.setAutoCommit(false);

            String check = """
                SELECT COUNT(*)
                FROM bookings
                JOIN movies ON bookings.movie_id = movies.id
                WHERE movies.title = ? AND bookings.show_time = ?
                """;

            try (PreparedStatement sql = db.prepareStatement(check)) {
                sql.setString(1, movie);
                sql.setString(2, time);

                try (ResultSet result = sql.executeQuery()) {
                    if (result.next() && result.getInt(1) > 0) {
                        db.rollback();
                        output.println("ERROR|Cannot remove a showtime with active bookings.");
                        return;
                    }
                }
            }

            try (PreparedStatement sql = db.prepareStatement("""
                    DELETE FROM showtime_seats
                    WHERE movie_id = (SELECT id FROM movies WHERE title = ?)
                    AND show_time = ?
                    """)) {
                sql.setString(1, movie);
                sql.setString(2, time);
                sql.executeUpdate();
            }

            int deleted;

            try (PreparedStatement sql = db.prepareStatement("""
                    DELETE FROM showtimes
                    WHERE movie_id = (SELECT id FROM movies WHERE title = ?)
                    AND show_time = ?
                    """)) {
                sql.setString(1, movie);
                sql.setString(2, time);
                deleted = sql.executeUpdate();
            }

            if (deleted == 0) {
                db.rollback();
                output.println("ERROR|Showtime not found.");
                return;
            }

            db.commit();
            output.println("SUCCESS|Showtime removed successfully!");

        } catch (SQLException e) {
            try {
                db.rollback();
            } catch (SQLException error) {
                error.printStackTrace();
            }

            e.printStackTrace();
            output.println("ERROR|Could not remove showtime.");

        } finally {
            try {
                db.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // remove movie method - admin gui only
    private static void removeMovie(Connection db, PrintWriter output, String movie) {

        if (movie == null || movie.isBlank()) {
            output.println("ERROR|Invalid movie.");
            return;
        }

        try {
            db.setAutoCommit(false);

            // cant delete if there are active bookings
            try (PreparedStatement sql = db.prepareStatement("""
                    SELECT COUNT(*)
                    FROM bookings
                    JOIN movies ON bookings.movie_id = movies.id
                    WHERE movies.title = ?
                    """)) {

                sql.setString(1, movie);

                try (ResultSet result = sql.executeQuery()) {
                    if (result.next() && result.getInt(1) > 0) {
                        db.rollback();
                        output.println("ERROR|Cannot remove a movie with active bookings.");
                        return;
                    }
                }
            }

            try (PreparedStatement sql = db.prepareStatement("""
                    DELETE FROM showtime_seats
                    WHERE movie_id = (SELECT id FROM movies WHERE title = ?)
                    """)) {
                sql.setString(1, movie);
                sql.executeUpdate();
            }

            try (PreparedStatement sql = db.prepareStatement("""
                    DELETE FROM showtimes
                    WHERE movie_id = (SELECT id FROM movies WHERE title = ?)
                    """)) {
                sql.setString(1, movie);
                sql.executeUpdate();
            }

            int deleted;

            try (PreparedStatement sql = db.prepareStatement("DELETE FROM movies WHERE title = ?")) {
                sql.setString(1, movie);
                deleted = sql.executeUpdate();
            }

            if (deleted == 0) {
                db.rollback();
                output.println("ERROR|Movie not found.");
                return;
            }

            db.commit();
            output.println("SUCCESS|Removed!");

        } catch (SQLException e) {
            try {
                db.rollback();
            } catch (SQLException error) {
                error.printStackTrace();
            }

            e.printStackTrace();
            output.println("ERROR|Could not remove movie.");

        } finally {
            try {
                db.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    private static void sendList(Connection db, PrintWriter output, String header, String query, String... values) throws SQLException {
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
