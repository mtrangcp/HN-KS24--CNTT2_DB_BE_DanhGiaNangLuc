package vn.rikkei.cinemabox.booking;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.ApiException;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;
import vn.rikkei.cinemabox.customer.Customer;
import vn.rikkei.cinemabox.customer.CustomerRepository;
import vn.rikkei.cinemabox.payment.PaymentGateway;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@Service
@Transactional
public class BookingService {
    private static final String CONFIRMED = "CONFIRMED";
    private static final String CANCELLED = "CANCELLED";

    private final BookingRepository bookings;
    private final CustomerRepository customers;
    private final ShowtimeRepository showtimes;
    private final PaymentGateway payments;

    public BookingService(BookingRepository bookings, CustomerRepository customers,
                          ShowtimeRepository showtimes, PaymentGateway payments) {
        this.bookings = bookings;
        this.customers = customers;
        this.showtimes = showtimes;
        this.payments = payments;
    }

    public BookingResponse create(CreateBookingRequest request) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + request.customerId()));
        Showtime showtime = lockShowtime(request.showtimeId());
        int quantity = request.quantity();
        if (showtime.getAvailableSeats() < quantity) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_ENOUGH_SEATS", "Suất chiếu không đủ ghế");
        }

        long total = Math.multiplyExact(showtime.getPrice(), quantity);
        if ("GOLD".equals(customer.getMemberLevel())) {
            // Tính 4/5 bằng số nguyên, làm tròn xuống tới đồng mà không nhân toàn bộ số tiền.
            total = total / 5 * 4 + total % 5 * 4 / 5;
        }

        showtime.setAvailableSeats(showtime.getAvailableSeats() - quantity);
        String paymentRef = payments.charge(customer.getId(), total);

        Booking booking = new Booking();
        booking.setCustomer(customer);
        booking.setShowtime(showtime);
        booking.setQuantity(quantity);
        booking.setTotalAmount(total);
        booking.setStatus(CONFIRMED);
        booking.setPaymentRef(paymentRef);
        return BookingResponse.from(bookings.save(booking));
    }

    public BookingResponse cancel(Long id) {
        Booking booking = bookings.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé id=" + id));
        if (!CONFIRMED.equals(booking.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Chỉ có thể huỷ vé đã xác nhận");
        }

        Showtime showtime = lockShowtime(booking.getShowtime().getId());
        showtime.setAvailableSeats(showtime.getAvailableSeats() + booking.getQuantity());
        booking.setStatus(CANCELLED);
        return BookingResponse.from(booking);
    }

    private Showtime lockShowtime(Long id) {
        return showtimes.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy suất chiếu id=" + id));
    }
}
