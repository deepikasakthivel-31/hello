import java.io.*;
import java.net.*;
import java.util.*;

public class ClientHandler implements Runnable {
    private Socket socket;
    private Set<PrintWriter> clientWriters;
    private PrintWriter out;
    private BufferedReader in;
    private String username;

    public ClientHandler(Socket socket, Set<PrintWriter> clientWriters) {
        this.socket = socket;
        this.clientWriters = clientWriters;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            // The 'true' parameter enables auto-flush for println
            out = new PrintWriter(socket.getOutputStream(), true);

            // Authentication/Naming phase
            while (true) {
                out.println("SUBMIT_NAME");
                username = in.readLine();
                if (username == null || username.trim().isEmpty()) {
                    continue;
                }
                break;
            }

            // Acknowledge username accepted
            out.println("NAME_ACCEPTED " + username);
            
            // Broadcast join notification
            broadcastMessage("SERVER: " + username + " has joined the chat!");

            // Add writer to the global list only after name is accepted
            clientWriters.add(out);

            // Continously read logic
            String message;
            while ((message = in.readLine()) != null) {
                System.out.println("Received: [" + username + "] " + message); // Log on server
                broadcastMessage(username + ": " + message);
            }
        } catch (IOException e) {
            System.out.println("Connection error with " + username + ": " + e.getMessage());
        } finally {
            // Cleanup on disconnect
            if (out != null) {
                clientWriters.remove(out);
            }
            if (username != null) {
                broadcastMessage("SERVER: " + username + " has left the chat.");
                System.out.println("Client disconnected: " + username);
            }
            try {
                socket.close();
            } catch (IOException e) {
                // Ignore silent closing errors
            }
        }
    }

    private void broadcastMessage(String message) {
        for (PrintWriter writer : clientWriters) {
            writer.println(message);
        }
    }
}
