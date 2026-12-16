package ru.amoev.finpulse.history;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "request_log")
public class RequestLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false)
    private long chatId;

    @Column(nullable = false, length = 32)
    private String command;

    @Column(length = 200)
    private String arguments;

    @Column(nullable = false)
    private boolean success;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RequestLog() {}

    public RequestLog(long chatId, String command, String arguments, boolean success, Instant createdAt) {
        this.chatId = chatId;
        this.command = command;
        this.arguments = arguments == null || arguments.isBlank()
                ? null
                : arguments.substring(0, Math.min(arguments.length(), 200));
        this.success = success;
        this.createdAt = createdAt;
    }

    public String getCommand() {
        return command;
    }

    public String getArguments() {
        return arguments;
    }

    public boolean isSuccess() {
        return success;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
