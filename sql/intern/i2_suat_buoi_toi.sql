-- I2. Suất chiếu buổi tối còn ghế (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.title, r.name as room_name, s.start_time, s.available_seats
from showtimes s
join movies m on m.id = s.movie_id
join rooms r on r.id = s.room_id
where s.start_time >= timestamp '2026-12-04 18:00:00'
    and s.start_time < timestamp '2026-12-05 00:00:00'
    and s.available_seats >= 1
order by start_time asc, room_name asc;