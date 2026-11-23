package com.weshare.client.net;

import com.weshare.common.protocol.Protocol;

/** Parsed "host[:port]" input. */
public record ServerAddress(String host, int port) {
    public static ServerAddress parse(String input) throws IllegalArgumentException {
        if (input == null || input.isBlank()) throw new IllegalArgumentException("Enter the server address, e.g. 192.168.1.42:5050");
        String s = input.trim();
        if (s.contains("://")) s = s.substring(s.indexOf("://") + 3);
        String host = s;
        int port = Protocol.DEFAULT_PORT;
        int colon = s.lastIndexOf(':');
        if (colon >= 0 && s.indexOf(':') == colon) { // single colon => host:port (not an IPv6 literal)
            host = s.substring(0, colon);
            try {
                port = Integer.parseInt(s.substring(colon + 1).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Port must be a number between 1 and 65535");
            }
            if (port < 1 || port > 65535) throw new IllegalArgumentException("Port must be a number between 1 and 65535");
        }
        host = host.trim();
        if (host.isEmpty()) throw new IllegalArgumentException("Enter the server address, e.g. 192.168.1.42:5050");
        return new ServerAddress(host, port);
    }

    @Override
    public String toString() {
        return host + ":" + port;
    }
}
