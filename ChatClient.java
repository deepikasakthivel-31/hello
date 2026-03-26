import java.io.*;
import java.net.*;
import java.util.*;

public class ChatClient {
    private static final String SERVER_ADDRESS = "127.0.0.1";
    private static final int PORT = 5000;

    public static void main(String[] args) {
        try {
            Socket socket = new Socket(SERVER_ADDRESS, PORT);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            Scanner scanner = new Scanner(System.in);

            // Phase 1: Authentication / Naming (Synchronous)
            while (true) {
                String serverMessage = in.readLine();
                if (serverMessage == null) {
                    System.out.println("Connection closed by server randomly.");
                    return;
                }
                
                if (serverMessage.startsWith("SUBMIT_NAME")) {
                    System.out.print("Enter your username: ");
                    String name = scanner.nextLine();
                    out.println(name);
                } else if (serverMessage.startsWith("NAME_ACCEPTED")) {
                    System.out.println("Connected to chat! Type your messages below (or type '/quit' to exit):");
                    break;
                } else {
                    // Just print normal msgs if they somehow occur during handshake
                    System.out.println(serverMessage); 
                }
            }

            // Phase 2: Start background thread to listen to real-time chat messages
            Thread listenerThread = new Thread(() -> {
                String serverMessage;
                try {
                    while ((serverMessage = in.readLine()) != null) {
                        System.out.println(serverMessage);
                    }
                } catch (IOException e) {
                    System.out.println("\n[Disconnected from server]");
                }
            });
            listenerThread.start();

            // Phase 3: Wait for user input from console in main thread
            while (true) {
                String userMessage = scanner.nextLine();
                if (userMessage.equalsIgnoreCase("/quit")) {
                    out.println(userMessage);
                    break;
                }
                out.println(userMessage);
            }

            System.out.println("Closing client connection...");
            socket.close();
            scanner.close();
            System.exit(0);

        } catch (IOException e) {
            System.out.println("Could not connect to server at " + SERVER_ADDRESS + ":" + PORT);
            System.out.println("Error: " + e.getMessage());
        }
    }
}
