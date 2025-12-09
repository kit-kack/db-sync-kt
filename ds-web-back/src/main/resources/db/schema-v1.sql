-- 模块模板
truncate table db_sync_module_template;
create table if not exists  `db_sync_module_template` (
    `parent_key` varchar(255),
    `key` varchar(255),
    `profile` varchar(255),
    `name` varchar(255),
    `desc` varchar(255),
    `language` varchar(255),
    `code` longtext,
    primary key(`parent_key`,`key`,`profile`)
);



create table if not exists  `db_sync_module` (
    `parent_key` varchar(255),
    `key` varchar(255),
    `profile` varchar(255),
    `scene_id` varchar(255),
    `name` varchar(255),
    `desc` varchar(255),
    `language` varchar(255),
    `code` longtext,
    primary key(`parent_key`,`key`,`profile`,`scene_id`)
);