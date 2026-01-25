create table if not exists `db_sync_user`(
    username varchar(255) primary key,
    realname varchar(255),
    password varchar(255),
    role varchar(255),
    oauth_user_id varchar(255),
    oauth_platform varchar(255),
    oauth_token varchar(255),
    avatar_id char(32)
);