import java.io.*;
import java.net.*;

public class MovieServer {
    public static void main(String[] args) throws IOException {
        try (ServerSocket server = new ServerSocket(5050)) {
            System.out.println("Movie server is running on port 5050.");

            while (true) {
                try (Socket client = server.accept()) {
                    client.setSoTimeout(3000);

                    BufferedReader input = new BufferedReader(
                            new InputStreamReader(client.getInputStream()));
                    PrintWriter output = new PrintWriter(client.getOutputStream(), true);

                    if ("PING".equals(input.readLine())) {
                        output.println("PONG");
                    } else {
                        output.println("Unknown request");
                    }
                } catch (IOException error) {
                    System.out.println("Connection error: " + error.getMessage());
                }
            }
        }
    }
}