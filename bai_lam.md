# Bài làm CinemaBox – Database + Backend

Họ tên: Hà Thị Minh Trang
Mã sinh viên:
Lớp: CNTT2

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [ ] I1  - [ ] I2  - [ ] I3  - [ ] Endpoint GET /api/rooms/{id}
- [ ] F1  - [ ] F2  - [ ] F3  - [ ] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú: Danh sách trên dùng để đối chiếu bài đã nộp ở mốc 1. Trong lượt hỗ trợ Pha 2, AI đã rà soát I3 và bổ sung I1, I2, F1, F2, F3, API phòng chiếu và API khách hàng.

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Transaction đặt vé dùng khóa ghi bi quan trên dòng suất chiếu từ lúc đọc số ghế đến lúc commit hoặc rollback. Các yêu cầu cùng suất kiểm tra số ghế lần lượt trên dữ liệu mới nhất, còn các suất khác khóa những dòng riêng. Test đồng thời kiểm tra cả trường hợp bán hết ghế và trường hợp xen kẽ giao dịch được chấp nhận với giao dịch bị từ chối. Ràng buộc CHECK trong H2 chặn cập nhật số ghế âm.

### Cách bạn hoàn tác khi thanh toán lỗi

Việc giảm ghế và ghi vé nằm trong cùng transaction. Nếu cổng thanh toán ném `PaymentFailedException`, ngoại lệ đi ra khỏi service để Spring rollback transaction, sau đó bộ xử lý lỗi trả 402 PAYMENT_FAILED. Khi hủy vé, service khóa vé rồi khóa suất chiếu để một vé chỉ được hoàn ghế một lần.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Các test mới trong `BookingApiTest` do AI hỗ trợ viết:

- `paymentRejectionRollsBackSeatReservation` kiểm tra mã 402, số ghế giữ nguyên và không phát sinh bản ghi đặt vé.
- `concurrentRequestsSellExactlyTheAvailableSeats` kiểm tra sáu yêu cầu đồng thời tranh sáu ghế, số vé bán ra và mã lỗi khi hết ghế.
- `concurrentPaymentFailuresDoNotConsumeSeats` kiểm tra yêu cầu GOLD và STANDARD chạy đồng thời, số ghế và bản ghi chỉ thay đổi khi thanh toán thành công.
- `cancellationRestoresSeatsOnlyOnce` kiểm tra giá GOLD làm tròn xuống, trả lại đủ ghế và từ chối hủy lần hai.
- `databaseRejectsNegativeSeatCount` kiểm tra H2 từ chối cập nhật số ghế âm.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Đọc đề và xác định phần còn thiếu của hai pha. | Sửa điều kiện thời gian, phép gom nhóm và ràng buộc SQL, bổ sung API phòng và khách theo cấu trúc API mẫu. | Bản sửa giữ I3 vì truy vấn đã khớp đề. Cả sáu tệp SQL được chạy trên H2 ở chế độ MySQL với dữ liệu mẫu. |
| 2 | Hoàn thiện đặt vé an toàn và phần nâng cao. | Dùng khóa ghi theo dòng, transaction cho đặt và hủy vé, CHECK cho số ghế. | Bản sửa dùng khóa cho cả đặt và hủy để tuần tự hóa thay đổi ghế trên cùng suất. Các test đồng thời kiểm tra mã phản hồi, số vé, mã thanh toán và số ghế trong H2. |
| 3 | Kiểm chứng tình huống thanh toán thất bại. | Dùng MockMvc gọi API với dữ liệu vượt hạn mức của cổng thanh toán có sẵn rồi truy vấn trực tiếp H2. | Bản sửa dùng cổng thanh toán có sẵn để kiểm tra cả mã 402 và dữ liệu thực tế sau transaction. |
