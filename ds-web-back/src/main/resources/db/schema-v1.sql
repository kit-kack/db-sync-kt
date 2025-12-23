-- 模块模板
create table if not exists  `db_sync_module_template` (
    `domain` varchar(255),
    `lookup` varchar(255),
    `profile` varchar(255),
    `name` varchar(255),
    `desc` varchar(255),
    `language` varchar(255),
    `code` longtext,
    primary key(`domain`,`lookup`,`profile`)
);



create table if not exists  `db_sync_module` (
    `domain` varchar(255),
    `lookup` varchar(255),
    `profile` varchar(255),
    `scene_id` varchar(255),
    `name` varchar(255),
    `desc` varchar(255),
    `language` varchar(255),
    `code` longtext,
    `disabled` boolean,
    primary key(`domain`,`lookup`,`profile`,`scene_id`)
);


-- 插入数据
insert ignore into `db_sync_module_template` values ('GENERAL_SYNC','ROOT','DEFAULT','通用同步','通过YAML配置形式来控制同步范围及逻辑',NULL,NULL);
insert ignore into `db_sync_module_template` values ('DICT_GEN','ROOT','DEFAULT','字典生成','帮助生成字典数据',NULL,NULL);
insert ignore into `db_sync_module_template` values ('GENERAL_SYNC','SYNC-YML','DEFAULT','字典同步','字典同步','yaml','dataSource: # 数据源配置
  base: # 基本参数
    driverClassName: #...
    jdbcUrl: #...
    username: #...
    password: #...
    schema: #... # 可选
    dialect: mysql #数据库方言，目前支持mysql、postgresql

  # 开发环境(可覆盖base参数)
  test:
    # ...
  # 测试环境(可覆盖base参数)
  dev:
    # ...

generate: # 生成配置
  async-enabled: true # 是否并发生成sql
  console-theme: dark # 控制台输出主题 dark: 深色 light: 浅色
  include-schema: false # 生成的sql是否包含schema
  sql-output-style: lowercase # sql关键字输出样式： lowercase:小写  uppercase: 大写
  update-statement: update # 对于更新语句如何处理： update: update语句  insert: 转换为delete+insert语句
  diff-ignore-columns: # 差异忽略的列
    - update_time
    - update_by
    - create_time
    - create_by
    - tm_update_time
    - tm_updater
    - tm_create_time
    - tm_creater
    - lstmntdate
    - lstmntuser
  table-data-sync: diff # full: 全量覆盖 diff: 差异覆盖
  sql-file-split: true # 是否拆分 data 和 structure 生成的sql
  retain-old-file-count: 3 # 保留多少个旧sql文件


conf: # 表配置，如出现字段名，请使用小写格式
  - table:
      search: #... 搜索条件，web界面可参考右下角说明
        - #...
      rules: #... 配置规则，web界面可参考右下角说明
        - ref: #...


data: # 表数据同步
  - xxxxx


structure: # 表结构同步
  - yyy
');



-- 增加字段
alter table `db_sync_scene` add  column if not exists `group_name` varchar(255) default null;
