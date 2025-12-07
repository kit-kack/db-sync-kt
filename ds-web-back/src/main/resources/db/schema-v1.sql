-- 模块模板
create table if not exists  `db_sync_module_template` (
    `parent_key` varchar(255),
    `key` varchar(255),
    `name` varchar(255),
    `desc` varchar(255),
    `code` longtext,
    primary key(`parent_key`,`key`)
);

replace into `db_sync_module_template`(`parent_key`,`key`,`name`,`desc`,`code`) values ('','DICT','字典配置','字段配置',NULL);
replace into `db_sync_module_template`(`parent_key`,`key`,`name`,`desc`,`code`) values ('DICT','ALL','查询所有字典，用于前端缓存匹配',NULL,NULL);
replace into `db_sync_module_template`(`parent_key`,`key`,`name`,`desc`,`code`) values ('DICT','GENERATE','生成字典SQL语句',NULL,NULL);