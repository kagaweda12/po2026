package agh.chatanonim.repository;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class MeetingRepositoryTest {

    @Autowired
    private MeetingRepository meetingRepository;

    // Test 1 - zapis i odczyt spotkania
    @Test
    void shouldSaveAndFindMeeting() {

        UUID hostId = UUID.randomUUID();

        Meeting meeting = new Meeting("Testowe spotkanie", hostId);

        meetingRepository.save(meeting);

        Optional<Meeting> result =
                meetingRepository.findById(meeting.getId());

        assertTrue(result.isPresent());

        assertEquals(meeting.getId(), result.get().getId());
        assertEquals("Testowe spotkanie", result.get().getName());
        assertEquals(hostId, result.get().getHostId());
        assertEquals(MeetingStatus.REGISTRATION,
                result.get().getStatus());
    }

    // Test 2 - wyszukiwanie spotkan prowadzacego
    @Test
    void shouldFindMeetingsByHostId() {

        UUID hostId = UUID.randomUUID();

        Meeting meeting1 = new Meeting("Spotkanie 1", hostId);
        Meeting meeting2 = new Meeting("Spotkanie 2", hostId);

        Meeting otherMeeting =
                new Meeting("Inne spotkanie", UUID.randomUUID());

        meetingRepository.save(meeting1);
        meetingRepository.save(meeting2);
        meetingRepository.save(otherMeeting);

        List<Meeting> meetings =
                meetingRepository.findByHostId(hostId);

        assertEquals(2, meetings.size());

        for (Meeting meeting : meetings) {
            assertEquals(hostId, meeting.getHostId());
        }
    }

    // Test 3 - zmiana statusu spotkania
    @Test
    void shouldUpdateMeetingStatus() {

        Meeting meeting =
                new Meeting("Test statusu", UUID.randomUUID());

        meetingRepository.save(meeting);

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        Optional<Meeting> result =
                meetingRepository.findById(meeting.getId());

        assertTrue(result.isPresent());

        assertEquals(MeetingStatus.CHAT,
                result.get().getStatus());
    }
}