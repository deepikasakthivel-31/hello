import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class ChatServer {
    private static final int PORT = 5000;
    // Thread-safe set of print writers to broadcast to all clients
    private static Set<PrintWriter> clientWriters = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) {
        System.out.println("Chat Server is running on port " + PORT + "...");
        ExecutorService pool = Executors.newFixedThreadPool(10); // Handle up to 10 concurrent clients
        
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connection from: " + clientSocket.getInetAddress());
                // Pass the socket and the shared writer list to a new thread
                pool.execute(new ClientHandler(clientSocket, clientWriters));
            }
        } catch (IOException e) {
            System.err.println("Error in server: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
