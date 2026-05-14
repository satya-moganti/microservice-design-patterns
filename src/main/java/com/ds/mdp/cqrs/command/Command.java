package com.ds.mdp.cqrs.command;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Base class for all commands in the CQRS pattern.
 */
public abstract class Command {

    private final String commandId;
    private final LocalDateTime timestamp;

    protected Command() {
        this.commandId = UUID.randomUUID().toString();
        this.timestamp = LocalDateTime.now();
    }

    public String getCommandId() { return commandId; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
