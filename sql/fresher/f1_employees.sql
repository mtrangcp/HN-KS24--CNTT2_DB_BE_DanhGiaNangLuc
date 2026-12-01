-- F1. Lệnh CREATE TABLE employees (xem đề). Chỉ tạo bảng employees, không sửa bảng có sẵn.
create table employees(
    id bigint auto_increment primary key,
    full_name varchar(100) not null,
    email varchar(150) not null unique ,
    role not null check (role in('CASHIER', 'MANAGER', 'TECHNICIAN')) ,
    room_id bigin,
    salary bigint not null check (salary >= 4000000),
    hired_at date not null default current_date
);