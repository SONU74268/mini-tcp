import java.net.*;
import java.util.Scanner;

public class MiniTCPClient {

    public static void main(String[] args) throws Exception {
        DatagramSocket socket = new DatagramSocket();
        socket.setSoTimeout(1000);

        InetAddress serverAddress = InetAddress.getByName("localhost");
        int port = 9999;

        Scanner scanner = new Scanner(System.in);

        // 🔥 HANDSHAKE (with retry)
        boolean connected = false;

        while (!connected) {
            send(socket, serverAddress, port, "SYN");
            log("Sent SYN");

            try {
                String response = receive(socket);
                log("Received: " + response);

                if (response.equals("SYN-ACK")) {
                    send(socket, serverAddress, port, "ACK-CONNECT");
                    log("Connection established ✅");
                    connected = true;
                }

            } catch (SocketTimeoutException e) {
                log("⏳ SYN timeout → retrying...");
            }
        }

        int seq = 1;

        // 🔥 DATA PHASE
        while (true) {
            System.out.print("Enter message (or exit): ");
            String input = scanner.nextLine();

            if (input.equalsIgnoreCase("exit")) break;

            String message = seq + "|" + input;

            boolean ackReceived = false;
            int retries = 0;

            while (!ackReceived && retries < 5) {
                send(socket, serverAddress, port, message);
                log("Sent: " + message);

                try {
                    String ack = receive(socket);
                    log("Received: " + ack);

                    if (ack.equals("ACK|" + seq)) {
                        ackReceived = true;
                        log("✅ ACK confirmed");
                    } else {
                        log("⚠️ Unexpected packet: " + ack);
                    }

                } catch (SocketTimeoutException e) {
                    retries++;
                    log("⏳ Timeout → retry " + retries);
                }
            }

            if (!ackReceived) {
                log("❌ Failed after retries");
                continue;
            }

            // receive response
            try {
                String response = receive(socket);

                if (!response.startsWith(seq + "|")) {
                    log("⚠️ Stale packet ignored: " + response);
                    continue;
                }

                log("Server response: " + response);

            } catch (SocketTimeoutException e) {
                log("⚠️ Response lost");
            }

            seq++;
        }

        // 🔥 FIN with retry
        boolean closed = false;

        while (!closed) {
            send(socket, serverAddress, port, "FIN");
            log("Sent FIN");

            try {
                String resp = receive(socket);

                if (resp.equals("FIN-ACK")) {
                    log("Connection closed cleanly 🔴");
                    closed = true;
                }

            } catch (SocketTimeoutException e) {
                log("⏳ FIN timeout → retrying...");
            }
        }

        socket.close();
    }

    private static void send(DatagramSocket socket, InetAddress addr, int port, String msg) throws Exception {
        byte[] data = msg.getBytes();
        DatagramPacket packet = new DatagramPacket(data, data.length, addr, port);
        socket.send(packet);
    }

    private static String receive(DatagramSocket socket) throws Exception {
        byte[] buf = new byte[1024];
        DatagramPacket packet = new DatagramPacket(buf, buf.length);
        socket.receive(packet);
        return new String(packet.getData(), 0, packet.getLength());
    }

    private static void log(String msg) {
        System.out.println("[CLIENT] " + msg);
    }
}