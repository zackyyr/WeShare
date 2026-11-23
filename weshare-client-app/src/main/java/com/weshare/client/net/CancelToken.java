package com.weshare.client.net;

import java.io.IOException;
import java.net.Socket;

/** Lets another thread (the UI's Pause button) abort a blocking transfer by closing its socket. */
public final class CancelToken {
    private volatile boolean cancelled;
    private volatile Socket socket;

    public void cancel() {
        cancelled = true;
        Socket s = socket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    public boolean isCancelled() {
        return cancelled;
    }

    void attach(Socket s) {
        this.socket = s;
        if (cancelled) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }
}
