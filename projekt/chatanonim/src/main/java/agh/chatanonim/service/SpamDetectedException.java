package agh.chatanonim.service;

// Wyjatek informujacy o wykryciu spamu
public class SpamDetectedException extends RuntimeException {

    public SpamDetectedException(String message) {
        super(message);
    }
}