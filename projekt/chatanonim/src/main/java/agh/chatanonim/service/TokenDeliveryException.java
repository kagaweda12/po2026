package agh.chatanonim.service;

public class TokenDeliveryException extends RuntimeException {

    public TokenDeliveryException(String message) {
        super(message);
    }
    //zachowujemy oryginalna przyczyne błędu (awarii)
    public TokenDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}