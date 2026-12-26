package dev.aushaif.bls;

public interface Session {
    interface Batch { void bls$poll(long now); }
    void bls$pump();
    interface Target { String bls$address(); }

    static String key(Thread connector, java.net.SocketAddress remote) {
        if (connector instanceof Target target) {
            String address = target.bls$address();
            if (address != null && !address.isBlank()) return "server:" + address;
        }
        return remote == null ? null : "socket:" + remote;
    }

    void bls$local();
}
