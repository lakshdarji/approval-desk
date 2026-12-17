create table company (
    id   uuid primary key,
    name varchar(120) not null unique
);

create table app_user (
    id            uuid primary key,
    company_id    uuid         not null references company (id),
    email         varchar(200) not null,
    full_name     varchar(120) not null,
    password_hash varchar(100) not null,
    role          varchar(20)  not null check (role in ('EMPLOYEE', 'MANAGER')),
    unique (id, company_id)
);
create unique index app_user_email on app_user (lower(email));

create table approval_request (
    id            uuid primary key,
    company_id    uuid          not null references company (id),
    requester_id  uuid          not null,
    type          varchar(20)   not null check (type in ('LEAVE', 'EXPENSE')),
    title         varchar(120)  not null,
    details       varchar(1000),
    start_date    date,
    end_date      date,
    amount        numeric(12, 2),
    status        varchar(20)   not null check (status in ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    decided_by_id uuid,
    decision_note varchar(500),
    created_at    timestamptz   not null,
    decided_at    timestamptz,
    version       bigint        not null default 0,
    -- The database itself refuses a request whose people belong to another company.
    foreign key (requester_id, company_id) references app_user (id, company_id),
    foreign key (decided_by_id, company_id) references app_user (id, company_id),
    check (type <> 'LEAVE' or (start_date is not null and end_date is not null and end_date >= start_date)),
    check (type <> 'EXPENSE' or (amount is not null and amount > 0))
);
create index approval_request_queue on approval_request (company_id, status, created_at desc);
create index approval_request_mine on approval_request (company_id, requester_id, created_at desc);
