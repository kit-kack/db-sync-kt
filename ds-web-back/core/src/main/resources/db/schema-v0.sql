create table if not exists  `db_sync_scene` (
    `id` char(32) primary key,
    `name` varchar(255) unique,
    `configuration` longtext,
    `logo_id` char(32) default null,
    `bg_id` char(32) default null,
    `sort` int default 0,
    `policy` varchar(32) default 'draft',
    `group_name` varchar(255),
    `test_pwd` varchar(255) default null,
    `dev_pwd` varchar(255) default null
);


create table if not exists  `db_sync_resources` (
    `id` char(32) primary key,
    res blob default null,
    `create_time` timestamp default null,
    remark varchar(255) default null,
    flag boolean default false
);
