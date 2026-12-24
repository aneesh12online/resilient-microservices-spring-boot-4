create table if not exists stock (
    sku       varchar(32) primary key,
    available int not null check (available >= 0)
);
create table if not exists processed_message (
    id varchar(64) primary key
);
create table if not exists outbox (
    id      bigserial primary key,
    type    varchar(64)  not null,
    payload varchar(500) not null,
    sent    boolean      not null default false
);
insert into stock (sku, available) values ('A1', 100), ('B2', 100)
on conflict do nothing;
