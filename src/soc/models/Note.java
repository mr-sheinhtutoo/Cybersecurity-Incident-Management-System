package soc.models;

import java.time.LocalDateTime;

public class Note {
    private final LocalDateTime timestamp;
    private final String author;
    private final String message;

    public Note(LocalDateTime timestamp, String author, String message) {
        this.timestamp = timestamp;
        this.author = author;
        this.message = message;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getAuthor() {
        return author;
    }

    public String getMessage() {
        return message;
    }
}
