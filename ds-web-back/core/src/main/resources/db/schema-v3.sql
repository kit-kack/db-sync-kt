create table if not exists  `db_sync_conf` (
    `item` varchar(32),
    `scene_id` varchar(32),
    `json` text,
    primary key(item,scene_id)
);