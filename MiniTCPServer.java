import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.HashMap;
import java.util.Map;

public class MiniTCPServer {

    enum State {
        LISTEN,
        SYN_RECEIVED,
        ESTABLISHED,
        CLOSED
    }

    private static Map<String, State> clientStates = new HashMap<>();

    private static final double DROP_RATE = 0.3; // 🔥 30% drop

    public static void main(String[] args) throws Exception {
        DatagramSocket socket = new DatagramSocket(9999);
        log("Server started on port 9999...");

        byte[] buffer = new byte[1024];

        while (true) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            socket.receive(packet);

            String msg = new String(packet.getData(), 0, packet.getLength());
            String clientId = packet.getAddress() + ":" + packet.getPort();

            clientStates.putIfAbsent(clientId, State.LISTEN);
            State state = clientStates.get(clientId);

            log("Client=" + clientId + " | State=" + state + " | Msg=" + msg);

            // 🔥 Simulate packet drop (incoming)
            if (shouldDrop("INCOMING", msg)) continue;

            switch (state) {

                case LISTEN:
                    if (msg.equals("SYN")) {
                        send(socket, packet, "SYN-ACK");
                        clientStates.put(clientId, State.SYN_RECEIVED);
                        log("LISTEN → SYN_RECEIVED");
                    }
                    break;

                case SYN_RECEIVED:
                    if (msg.equals("ACK-CONNECT")) {
                        clientStates.put(clientId, State.ESTABLISHED);
                        log("Connection established ✅");
                    }
                    break;

                case ESTABLISHED:

                    if (msg.equals("FIN")) {
                        send(socket, packet, "FIN-ACK");
                        clientStates.put(clientId, State.CLOSED);
                        log("Connection closed 🔴");
                        break;
                    }

                    try {
                        String[] parts = msg.split("\\|", 3);
                        int seq = Integer.parseInt(parts[0]);
                        String data = parts[1];

                        log("DATA received SEQ=" + seq);

                        // ACK (may be dropped)
                        send(socket, packet, "ACK|" + seq);

                        // Response (may be dropped)
                        send(socket, packet, seq + "|Echo: " + data);

                    } catch (Exception e) {
                        log("Invalid packet");
                    }
                    break;

                case CLOSED:
                    log("Ignoring closed client");
                    break;
            }
        }
    }

    private static void send(DatagramSocket socket, DatagramPacket packet, String msg) throws Exception {

        // 🔥 Simulate outgoing drop
        if (shouldDrop("OUTGOING", msg)) return;

        byte[] data = msg.getBytes();
        DatagramPacket response = new DatagramPacket(
                data,
                data.length,
                packet.getAddress(),
                packet.getPort()
        );

        socket.send(response);
        log("Sent: " + msg);
    }

    private static boolean shouldDrop(String type, String msg) {
        if (Math.random() < DROP_RATE) {
            log("💥 DROPPED " + type + " packet: " + msg);
            return true;
        }
        return false;
    }

    private static void log(String msg) {
        System.out.println("[SERVER] " + msg);
    }
}