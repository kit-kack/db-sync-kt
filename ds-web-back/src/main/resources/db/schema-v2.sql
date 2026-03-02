create table if not exists `db_sync_user`(
    username varchar(255) primary key,
    realname varchar(255),
    password varchar(255),
    salt varchar(255),
    role varchar(255),
    oauth_user_id varchar(255),
    oauth_platform varchar(255),
    oauth_token varchar(255),
    avatar_id char(32)
);

create table if not exists  `db_sync_invite` (
    username varchar(32),
    scene_id varchar(32),
    invite_code varchar(32),
    invite_role varchar(32),
    create_time datetime,
    primary key(username,scene_id)
);

create table if not exists  `db_sync_invite_code` (
     invite_code varchar(32),
     scene_id varchar(32),
     invite_role varchar(32),
     expire_time datetime,
     remain_count int,
     primary key(invite_code)
);


-- 增加字段
alter table `db_sync_scene` add column if not exists `test_pwd` varchar(255) default null;
alter table `db_sync_scene` add column if not exists `dev_pwd` varchar(255) default null;


create table if not exists  `db_sync_config` (
    `item` varchar(32),
    `json` json,
    primary key(item)
);