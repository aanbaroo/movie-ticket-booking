# movie-ticket-booking
Java client-server movie ticket booking system with SQLite

## Day 1 — Movie Browser

The app displays four sample movies in a Java Swing window.

![Movie browser showing four sample movies](screenshots/day-01.png)


## Day 2 — Server Connection

The movie browser sends PING to the Java server and displays the PONG response.

![Movie browser showing the PONG response](screenshots/Day-02.png)

## Day 3 — Movies from SQLite

Clicking Load Movies displays four movie titles that the Java server reads from SQLite.

![Movie browser showing four movies loaded from SQLite](screenshots/day-03.png)

## Day 4 — Movie Showtimes

Select a movie and click Show Times to see its showtimes from SQLite.

![Showtimes for Wicked](screenshots/day-04.png)

## Day 5 — Seat Availability

After choosing a showtime, users can see booked seats and select an available seat.

![Seat availability for Wicked at 4:30 PM](screenshots/day-05.png)

## Day 6 - Seat Booking + Prevent Duplicates

After selecting a seat, users can now actually book the seat and recieve a confirmation number.

If two clients attempt to book the same seat, the client who attempts to book the same seat as the first client, the booking will not go through and they will be prompted with a message informing them that the seat is no longer available. 

### Seat booking UI:
![Seat Booking button for Inside Out 2 at 1:00 PM](screenshots/Day-06.png)

### Client A and B attempting to book the same seat:
![Client A and B booking the same seat result](screenshots/Day-06-pt3.png)

<sub><i>— Ayah</i></sub>

## Day 7 - UI Update + Multi-seat Selection

Implemented conditional rendering to show whether or not the user has selected a seat yet. 

Added the option to select multiple seats in one booking. Only one confirmation number is generated per booking instead of per seat.

Added a refreshTimer to update the UI to the user if another user books the seat while they are viewing the seat selection page.

### Selecting multiple seats in one booking session:

![Selecting multiple seats in one booking session](screenshots/Day-07-pt1.png)

### Multiple seats booked under one booking with one unique confirmation number + UI seat map update:

![Multiple seats booked under one booking with one unique confirmation number + UI seat map update](screenshots/Day-07-pt2.png)

<sub><i>— Ayah</i></sub>

## Day 8 - Booking Cancellation + Clipboard Feature 

Gives the user an option to cancel a booking by providing their confirmation code. Also added a feature to copy the confirmation code to the users clipboard. If a user decides to cancel their booking, the seats will be released and will be avaiable to purchase again.

### Booking + Copy to Clipboard button:
![Booking + Copy to Clipboard button](screenshots/Day-08-pt1.png)
![Copy to Clipboard success](screenshots/Day-08-pt2.png)

### Cancel booking option pane + cancellation success info message:
![Cancel booking option pane](screenshots/Day-08-pt3.png)
![Cancellation success info message](screenshots/Day-08-pt4.png)

### Invalid confirmation code error message:
![Invalid confirmation code error message](screenshots/Day-08-pt5.png)

<sub><i>— Ayah</i></sub>

## Day 9 - Improved GUI Error Handling

Added better GUI text and an error dialog box clearly communicating to the user what is wrong.

### Improved GUI + error dialog box:
![Improved GUI + error dialog box](screenshots/Day-09-pt1.png)

<sub><i>— Ayah</i></sub>

## Day 10 – Admin Functionality and Final Testing

Added movie and showtime management to the admin dashboard.
Tested ticket booking, cancellation, and database updates.

![Admin Dashboard](screenshots/day-10.png)

![Successful Cancellation](screenshots/day-10-cancellation.png)

![Updated Dashboard](screenshots/day-10-after-cancellation.png)

## Day 11 - Styling with FlatLaf (Dark on MacOS) + Icons

Added a few icons, better spacing, dark theme, seat colors showing seat availibility 

### GUI
![GUI](screenshots/day-11-pt1.png)

### Improved Seat selection GUI
![Seat selection GUI](screenshots/day-11-pt2.png)

<sub><i>— Ayah</i></sub>