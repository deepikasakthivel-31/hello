import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;

public class WebSocketClientHandler implements Runnable {
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final Map<String, String> headers;
    private String username = "Unknown";

    private static final String WS_MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    public WebSocketClientHandler(Socket socket, InputStream in,
                                  OutputStream out, Map<String, String> headers) {
        this.socket  = socket;
        this.in      = in;
        this.out     = out;
        this.headers = headers;
    }

    @Override
    public void run() {
        try {
            performHandshake();

            // Ask for username
            sendTextFrame("SUBMIT_NAME");
            String name = readTextFrame();
            if (name == null || name.trim().isEmpty()) { socket.close(); return; }
            this.username = name.trim();

            sendTextFrame("NAME_ACCEPTED " + username);
            ChatWebSocketServer.broadcast("SERVER: " + username + " has joined the chat!");
            System.out.println("[WebChat] " + username + " connected.");

            // Main loop
            String msg;
            while ((msg = readTextFrame()) != null) {
                if (msg.equalsIgnoreCase("/quit")) break;
                String full = username + ": " + msg;
                System.out.println("[WebChat] " + full);
                ChatWebSocketServer.broadcast(full);
            }

        } catch (IOException | NoSuchAlgorithmException e) {
            // Client disconnected abruptly
        } finally {
            ChatWebSocketServer.removeClient(this);
            ChatWebSocketServer.broadcast("SERVER: " + username + " has left the chat.");
            System.out.println("[WebChat] " + username + " disconnected.");
            try { socket.close(); } catch (IOException e) { /* ignore */ }
        }
    }

    // ── WebSocket Handshake ────────────────────────────────────────────────────
    private void performHandshake() throws IOException, NoSuchAlgorithmException {
        String key = headers.get("sec-websocket-key");
        if (key == null) throw new IOException("Missing Sec-WebSocket-Key");

        String accept = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-1")
                .digest((key + WS_MAGIC).getBytes("UTF-8")));

        String response = "HTTP/1.1 101 Switching Protocols\r\n"
                        + "Upgrade: websocket\r\n"
                        + "Connection: Upgrade\r\n"
                        + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n";
        out.write(response.getBytes("UTF-8"));
        out.flush();
    }

    // ── Read one WebSocket frame (client→server, masked) ──────────────────────
    String readTextFrame() throws IOException {
        while (true) {
            int b0 = in.read(); if (b0 == -1) return null;
            int b1 = in.read(); if (b1 == -1) return null;

            int opcode      = b0 & 0x0F;
            boolean masked  = (b1 & 0x80) != 0;
            long payloadLen = b1 & 0x7F;

            if (payloadLen == 126) {
                payloadLen = ((in.read() & 0xFF) << 8) | (in.read() & 0xFF);
            } else if (payloadLen == 127) {
                payloadLen = 0;
                for (int i = 0; i < 8; i++)
                    payloadLen = (payloadLen << 8) | (in.read() & 0xFF);
            }

            byte[] maskKey = new byte[4];
            if (masked) readFully(maskKey);

            byte[] payload = new byte[(int) payloadLen];
            readFully(payload);

            if (masked)
                for (int i = 0; i < payload.length; i++)
                    payload[i] ^= maskKey[i % 4];

            if (opcode == 0x8) return null;           // Close frame
            if (opcode == 0x1)                        // Text frame
                return new String(payload, "UTF-8");
            // Ping / continuation frames: loop and read next frame
        }
    }

    // ── Send one WebSocket frame (server→client, NOT masked) ─────────────────
    synchronized void sendTextFrame(String text) throws IOException {
        byte[] payload = text.getBytes("UTF-8");
        int len = payload.length;
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(0x81); // FIN + Text opcode

        if (len <= 125) {
            frame.write(len);
        } else if (len <= 65535) {
            frame.write(126);
            frame.write((len >> 8) & 0xFF);
            frame.write(len & 0xFF);
        } else {
            frame.write(127);
            for (int i = 7; i >= 0; i--)
                frame.write((int) ((len >> (i * 8)) & 0xFF));
        }
        frame.write(payload);
        out.write(frame.toByteArray());
        out.flush();
    }

    // ── Helper: read exactly buf.length bytes ─────────────────────────────────
    private void readFully(byte[] buf) throws IOException {
        int read = 0;
        while (read < buf.length) {
            int r = in.read(buf, read, buf.length - read);
            if (r == -1) throw new IOException("Stream closed");
            read += r;
        }
    }
}
