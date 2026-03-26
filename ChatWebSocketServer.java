import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class ChatWebSocketServer {
    static final int PORT = 8080;
    static Set<WebSocketClientHandler> clients = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println("  LocalChat Web Server running on port " + PORT);
        System.out.println("  Open: http://127.0.0.1:" + PORT + " in your browser");
        System.out.println("=================================================");

        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket client = serverSocket.accept();
                pool.execute(() -> handleConnection(client));
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }

    static void handleConnection(Socket socket) {
        try {
            InputStream rawIn   = socket.getInputStream();
            OutputStream rawOut = socket.getOutputStream();

            // --- Read HTTP request headers ---
            StringBuilder sb = new StringBuilder();
            Map<String, String> headers = new LinkedHashMap<>();
            String requestLine = null;

            while (true) {
                int b = rawIn.read();
                if (b == -1) { socket.close(); return; }
                sb.append((char) b);
                if (sb.length() >= 2
                        && sb.charAt(sb.length() - 2) == '\r'
                        && sb.charAt(sb.length() - 1) == '\n') {
                    String line = sb.toString().trim();
                    sb.setLength(0);
                    if (line.isEmpty()) break;
                    if (requestLine == null) { requestLine = line; }
                    else {
                        int idx = line.indexOf(':');
                        if (idx != -1)
                            headers.put(line.substring(0, idx).trim().toLowerCase(),
                                        line.substring(idx + 1).trim());
                    }
                }
            }

            String upgrade = headers.getOrDefault("upgrade", "");
            if ("websocket".equalsIgnoreCase(upgrade)) {
                // --- WebSocket connection ---
                WebSocketClientHandler handler =
                    new WebSocketClientHandler(socket, rawIn, rawOut, headers);
                clients.add(handler);
                handler.run();
            } else {
                // --- Serve index.html ---
                File f = new File("index.html");
                byte[] content = f.exists()
                    ? Files.readAllBytes(f.toPath())
                    : "<h1>index.html not found in server directory!</h1>".getBytes("UTF-8");
                String resp = "HTTP/1.1 200 OK\r\n"
                            + "Content-Type: text/html; charset=UTF-8\r\n"
                            + "Content-Length: " + content.length + "\r\n"
                            + "Connection: close\r\n\r\n";
                rawOut.write(resp.getBytes("UTF-8"));
                rawOut.write(content);
                rawOut.flush();
                socket.close();
            }
        } catch (IOException e) {
            try { socket.close(); } catch (IOException ex) { /* ignore */ }
        }
    }

    static void broadcast(String message) {
        for (WebSocketClientHandler c : clients) {
            try { c.sendTextFrame(message); } catch (IOException e) { /* skip dead client */ }
        }
    }

    static void removeClient(WebSocketClientHandler h) {
        clients.remove(h);
    }
}
