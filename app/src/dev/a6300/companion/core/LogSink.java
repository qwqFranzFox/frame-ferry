package dev.a6300.companion.core;

/** Sink for human-readable diagnostic lines. The core never touches a view. */
public interface LogSink {
    void line(String s);
}
