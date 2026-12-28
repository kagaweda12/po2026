package agh.chatanonim.service;

// Ponowna rejestracja tego samego uczestnika
public class DuplicateRegistrationException
        extends IllegalStateException {

    public DuplicateRegistrationException() {

        super("Uczestnik jest juz zarejestrowany");
    }
}