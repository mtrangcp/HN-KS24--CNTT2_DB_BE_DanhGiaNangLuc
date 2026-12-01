-- F2. Số phim và số vé theo thể loại (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.genre,
       coalesce(sum(m.id), 0) as so_phim,
       coalesce(sum(b.quantity), 0) AS so_ve
from movies m
join showtimes s on m.id = s.movie_id
join bookings b on s.id = b.showtime_id
where b.status = 'CONFIRMED'
group by m.genre
order by so_ve desc , m.genre asc;