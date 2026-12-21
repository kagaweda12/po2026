package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class MeetingServiceTest {

    @Autowired
    private MeetingService meetingService;

    private UUID hostId;
    private Meeting meeting;

    // Przygotowanie spotkania przed kazdym testem
    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "Testowe spotkanie", hostId);
    }

    // Test 1 - tworzenie spotkania
    @Test
    void shouldCreateMeeting() {

        Meeting result = meetingService.getMeetingById(
                meeting.getId());

        assertNotNull(result.getId());

        assertEquals("Testowe spotkanie", result.getName());
        assertEquals(hostId, result.getHostId());

        assertEquals(MeetingStatus.REGISTRATION,
                result.getStatus());
    }

    // Test 2 - pusta nazwa spotkania
    @Test
    void shouldRejectEmptyMeetingName() {

        assertThrows(IllegalArgumentException.class, () -> {
            meetingService.createMeeting("   ", hostId);
        });
    }

    // Test 3 - brak prowadzacego
    @Test
    void shouldRejectMissingHost() {

        assertThrows(IllegalArgumentException.class, () -> {
            meetingService.createMeeting("Spotkanie", null);
        });
    }

    // Test 4 - nieistniejace spotkanie
    @Test
    void shouldRejectNonExistingMeeting() {

        UUID wrongId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () -> {
            meetingService.getMeetingById(wrongId);
        });
    }

    // Test 5 - pobieranie spotkan prowadzacego
    @Test
    void shouldGetMeetingsByHostId() {

        meetingService.createMeeting(
                "Drugie spotkanie", hostId);

        meetingService.createMeeting(
                "Cudze spotkanie", UUID.randomUUID());

        List<Meeting> meetings =
                meetingService.getMeetingsByHostId(hostId);

        assertEquals(2, meetings.size());

        for (Meeting m : meetings) {
            assertEquals(hostId, m.getHostId());
        }
    }

    // Test 6 - poprawny prowadzacy
    @Test
    void shouldAcceptCorrectHost() {

        assertDoesNotThrow(() -> {
            meetingService.validateHost(
                    meeting.getId(), hostId);
        });
    }

    // Test 7 - proba zarzadzania cudzym spotkaniem
    @Test
    void shouldRejectWrongHost() {

        UUID wrongHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () -> {
            meetingService.validateHost(
                    meeting.getId(), wrongHostId);
        });

        assertThrows(SecurityException.class, () -> {
            meetingService.changeStatus(
                    meeting.getId(),
                    wrongHostId,
                    MeetingStatus.CHAT);
        });

        Meeting result = meetingService.getMeetingById(
                meeting.getId());

        assertEquals(MeetingStatus.REGISTRATION,
                result.getStatus());
    }

    // Test 8 - prawidlowy cykl zycia spotkania
    @Test
    void shouldChangeMeetingStatusCorrectly() {

        UUID id = meeting.getId();

        meetingService.changeStatus(
                id, hostId, MeetingStatus.CHAT);

        assertEquals(MeetingStatus.CHAT,
                meetingService.getMeetingById(id).getStatus());

        meetingService.changeStatus(
                id, hostId, MeetingStatus.SURVEY);

        assertEquals(MeetingStatus.SURVEY,
                meetingService.getMeetingById(id).getStatus());

        meetingService.changeStatus(
                id, hostId, MeetingStatus.FINISHED);

        assertEquals(MeetingStatus.FINISHED,
                meetingService.getMeetingById(id).getStatus());
    }

    // Test 9 - proba pominiecia czatu
    @Test
    void shouldRejectSkippingChat() {

        assertThrows(IllegalStateException.class, () -> {
            meetingService.changeStatus(
                    meeting.getId(),
                    hostId,
                    MeetingStatus.SURVEY);
        });

        assertEquals(MeetingStatus.REGISTRATION,
                meetingService.getMeetingById(
                        meeting.getId()).getStatus());
    }

    // Test 10 - proba powrotu do rejestracji
    @Test
    void shouldRejectReturningToRegistration() {

        UUID id = meeting.getId();

        meetingService.changeStatus(
                id, hostId, MeetingStatus.CHAT);

        assertThrows(IllegalStateException.class, () -> {
            meetingService.changeStatus(
                    id, hostId, MeetingStatus.REGISTRATION);
        });

        assertEquals(MeetingStatus.CHAT,
                meetingService.getMeetingById(id).getStatus());
    }

    // Test 11 - ponowne otwarcie zakonczonego spotkania
    @Test
    void shouldRejectReopeningFinishedMeeting() {

        UUID id = meeting.getId();

        meetingService.changeStatus(
                id, hostId, MeetingStatus.CHAT);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.SURVEY);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.FINISHED);

        assertThrows(IllegalStateException.class, () -> {
            meetingService.changeStatus(
                    id, hostId, MeetingStatus.CHAT);
        });

        assertEquals(MeetingStatus.FINISHED,
                meetingService.getMeetingById(id).getStatus());
    }
}