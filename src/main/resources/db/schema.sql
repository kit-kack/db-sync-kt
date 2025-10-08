create table if not exists  `db_sync_scene` (
    id int primary key auto_increment,
    `name` varchar(255) unique,
    `configuration` longtext,
    `last_execution_time` timestamp default null,
    `logo` longblob default null,
    `sort` int default 0
);
