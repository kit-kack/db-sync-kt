create table if not exists  `db_sync_scene` (
    `id` char(32) primary key,
    `name` varchar(255) unique,
    `configuration` longtext,
    `logo_id` char(32) default null,
    `bg_id` char(32) default null,
    `sort` int default 0,
    `policy` varchar(32) default 'draft'
);


create table if not exists  `db_sync_resources` (
    `id` char(32) primary key,
    res blob default null,
    `create_time` timestamp default null,
    remark varchar(255) default null,
    flag boolean default false
);

create table if not exists  `db_sync_visit` (
    session_id varchar(32),
    scene_id varchar(32),
    primary key(session_id,scene_id)
);

-- create table if not exists  `db_sync_monitor` (
--                                                 id int primary key auto_increment,
--                                                 `name` varchar(255) unique,
--     `configuration` longtext,
--     `last_execution_time` timestamp default null,
--     `logo` longblob default null,
--     `sort` int default 0
--     );