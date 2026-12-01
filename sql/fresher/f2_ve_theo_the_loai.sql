-- F2. Số phim và số vé theo thể loại (xem đề). Viết MỘT câu SELECT bên dưới, kết thúc bằng dấu ;
select m.genre,
       count(distinct m.id) as so_phim,
       coalesce(sum(b.quantity), 0) AS so_ve
from movies m
left join showtimes s on m.id = s.movie_id
left join bookings b on s.id = b.showtime_id and b.status = 'CONFIRMED'
group by m.genre
order by so_ve desc , m.genre asc;
