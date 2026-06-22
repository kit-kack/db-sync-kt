create table if not exists "db_sync_scene" (
        "id" char(32) primary key,
        "name" varchar(255) unique,
        "configuration" text,
        "logo_id" char(32) default null,
        "bg_id" char(32) default null,
        "sort" int default 0,
        "policy" varchar(32) default 'draft',
        "group_name" varchar(255),
        "test_pwd" varchar(255) default null,
        "dev_pwd" varchar(255) default null
);


create table if not exists "db_sync_resources" (
        "id" char(32) primary key,
        res bytea default null,
        "create_time" timestamp default null,
        remark varchar(255) default null,
        flag boolean default false
);

-- 模块模板
create table if not exists "db_sync_module_template" (
      "domain" varchar(32),
      "lookup" varchar(32),
      "profile" varchar(255),
      "name" varchar(255),
      "desc" varchar(255),
      "language" varchar(255),
      "code" text,
      primary key("domain","lookup","profile")
);



create table if not exists "db_sync_module" (
     "domain" varchar(32),
     "lookup" varchar(32),
     "profile" varchar(255),
     "scene_id" varchar(32),
     "name" varchar(255),
     "desc" varchar(255),
     "language" varchar(255),
     "code" text,
     "disabled" boolean,
     primary key("domain","lookup","profile","scene_id")
);


-- 插入数据
insert into "db_sync_module_template" values ('GENERAL_SYNC','ROOT','DEFAULT','通用同步','通过YAML配置形式来控制同步范围及逻辑',NULL,NULL)
on conflict("domain","lookup","profile") do nothing;
insert into "db_sync_module_template" values ('DICT_GEN','ROOT','DEFAULT','字典生成','帮助生成字典数据',NULL,NULL)
on conflict("domain","lookup","profile") do nothing;
insert into "db_sync_module_template" values ('GENERAL_SYNC','SYNC-YML','DEFAULT','通用同步YAML配置','通用同步YAML配置','yaml','dataSource: # 数据源配置
  base: # 基本参数
    # driverClassName: ...
    # jdbcUrl: ...
    # username: ...
    # password: ...
    # schema: ... # 可选
    dialect: mysql #数据库方言，目前支持mysql、postgresql

  # 开发环境(可覆盖base参数)
  dev:
    # ...
  # 测试环境(可覆盖base参数)
  test:
    # ...

generate: # 生成配置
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
      rules: #... 配置规则，web界面可参考右下角说明
        - ref: #...


data: # 表数据同步
  - xxxxx


structure: # 表结构同步
  - yyy
')
on conflict("domain","lookup","profile") do nothing;

create table if not exists "db_sync_user"(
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

create table if not exists "db_sync_invite" (
     username varchar(32),
     scene_id varchar(32),
     invite_code varchar(32),
     invite_role varchar(32),
     create_time timestamp,
     primary key(username,scene_id)
);

create table if not exists "db_sync_invite_code" (
      invite_code varchar(32),
      scene_id varchar(32),
      invite_role varchar(32),
      expire_time timestamp,
      remain_count int,
      primary key(invite_code)
);

create table if not exists "db_sync_conf" (
       "item" varchar(32),
       "scene_id" varchar(32),
       "json" text,
       primary key(item,scene_id)
);
