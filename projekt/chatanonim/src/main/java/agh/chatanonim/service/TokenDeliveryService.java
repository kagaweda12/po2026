package agh.chatanonim.service;

import java.util.UUID;

public interface TokenDeliveryService {

    void sendToken(String email, UUID meetingId, String token);

}