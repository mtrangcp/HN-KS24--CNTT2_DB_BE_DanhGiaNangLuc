package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookingApiTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;

    @Test
    void paymentRejectionRollsBackSeatReservation() throws Exception {
        long showtime = addShowtime(250_000, 7);
        book(2, showtime, 5).andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));
        assertEquals(7, seats(showtime));
        assertEquals(0, jdbc.queryForObject("select count(*) from bookings where showtime_id = ?",
                Integer.class, showtime));
    }

    @Test
    void concurrentRequestsSellExactlyTheAvailableSeats() throws Exception {
        long showtime = addShowtime(80_000, 6);
        List<Integer> statuses = concurrently(showtime, List.of(2, 2, 2, 2, 2, 2), 2);
        assertEquals(3, statuses.stream().filter(code -> code == 201).count());
        assertEquals(3, statuses.stream().filter(code -> code == 409).count());
        assertEquals(0, seats(showtime));
        assertConfirmed(showtime, 6);
    }

    @Test
    void concurrentPaymentFailuresDoNotConsumeSeats() throws Exception {
        long showtime = addShowtime(250_000, 30);
        List<Integer> statuses = concurrently(showtime, List.of(1, 2, 1, 2, 1, 2, 1, 2), 5);
        for (int i = 0; i < statuses.size(); i++) {
            assertEquals(i % 2 == 0 ? 201 : 402, statuses.get(i));
        }
        assertEquals(10, seats(showtime));
        assertConfirmed(showtime, 20);
        assertEquals(4, jdbc.queryForObject("select count(*) from bookings where showtime_id = ?",
                Integer.class, showtime));
    }

    @Test
    void cancellationRestoresSeatsOnlyOnce() throws Exception {
        long showtime = addShowtime(80_003, 2);
        String body = book(1, showtime, 2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(128004))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andReturn().getResponse().getContentAsString();
        long booking = json.readTree(body).get("id").asLong();
        assertEquals(0, seats(showtime));

        mvc.perform(post("/api/bookings/{id}/cancel", booking)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post("/api/bookings/{id}/cancel", booking)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
        assertEquals(2, seats(showtime));
        assertConfirmed(showtime, 0);
    }

    @Test
    void databaseRejectsNegativeSeatCount() {
        long showtime = addShowtime(80_000, 2);
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("update showtimes set available_seats = -1 where id = ?", showtime));
        assertEquals(2, seats(showtime));
    }

    private List<Integer> concurrently(long showtime, List<Integer> customers, int quantity) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(customers.size());
        CountDownLatch ready = new CountDownLatch(customers.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> responses = new ArrayList<>();
            for (int customer : customers) {
                responses.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Không nhận được tín hiệu bắt đầu");
                    }
                    var response = book(customer, showtime, quantity).andReturn().getResponse();
                    if (response.getStatus() == 409) {
                        assertEquals("NOT_ENOUGH_SEATS", json.readTree(response.getContentAsString()).get("error").asText());
                    }
                    if (response.getStatus() == 402) {
                        assertEquals("PAYMENT_FAILED", json.readTree(response.getContentAsString()).get("error").asText());
                    }
                    return response.getStatus();
                }));
            }
            if (!ready.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Chưa đủ luồng gửi yêu cầu");
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> response : responses) {
                statuses.add(response.get(15, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            executor.shutdownNow();
        }
    }

    private ResultActions book(int customer, long showtime, int quantity) throws Exception {
        return mvc.perform(post("/api/bookings").contentType("application/json").content("""
                {"customerId": %d, "showtimeId": %d, "quantity": %d}
                """.formatted(customer, showtime, quantity)));
    }

    private long addShowtime(long price, int seats) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("""
                    insert into showtimes (movie_id, room_id, start_time, price, available_seats)
                    values (1, 1, current_timestamp, ?, ?)
                    """, new String[]{"ID"});
            statement.setLong(1, price);
            statement.setInt(2, seats);
            return statement;
        }, key);
        return key.getKey().longValue();
    }

    private int seats(long showtime) {
        return jdbc.queryForObject("select available_seats from showtimes where id = ?", Integer.class, showtime);
    }

    private void assertConfirmed(long showtime, int quantity) {
        assertEquals(quantity, jdbc.queryForObject("""
                select coalesce(sum(quantity), 0) from bookings where showtime_id = ? and status = 'CONFIRMED'
                """, Integer.class, showtime));
        assertEquals(0, jdbc.queryForObject("""
                select count(*) from bookings
                where showtime_id = ? and status = 'CONFIRMED' and (payment_ref is null or payment_ref = '')
                """, Integer.class, showtime));
    }
}
