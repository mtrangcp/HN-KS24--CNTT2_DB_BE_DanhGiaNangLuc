package vn.rikkei.cinemabox.showtime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class RoomService {
    private final RoomRepository rooms;
    private final ShowtimeRepository showtimes;

    public RoomService(RoomRepository rooms, ShowtimeRepository showtimes) {
        this.rooms = rooms;
        this.showtimes = showtimes;
    }

    public RoomResponse getById(Long id) {
        Room room = rooms.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phòng id=" + id));
        return new RoomResponse(room.getId(), room.getName(), room.getTotalSeats(), showtimes.countByRoomId(id));
    }
}
