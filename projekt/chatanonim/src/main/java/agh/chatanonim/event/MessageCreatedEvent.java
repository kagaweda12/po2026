package agh.chatanonim.event;

import agh.chatanonim.model.Message;

import java.util.Objects;

// Zdarzenie utworzenia nowej wiadomosci
public record MessageCreatedEvent(Message message) {

    public MessageCreatedEvent {

        Objects.requireNonNull(message);
    }
}