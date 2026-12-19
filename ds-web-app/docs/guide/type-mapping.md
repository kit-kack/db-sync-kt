# 默认 type-mapping 映射配置

本页列出内置资源 `ds-core/base/src/main/resources/type-mapping/` 中提供的全部默认字段类型映射，按「源方言 → 目标方言」组织，已展开 `@extend@` 继承内容。

::: tip 说明
- 默认映射无需在场景配置中填写；如需覆盖，在场景 YAML 顶层 `type-mapping` 中只写需要修改的条目，未列出的类型继续使用本页默认映射，详见 [类型映射配置](./getting-started#type-mapping)。
- 「目标类型模板」为内置原始模板，其中 `${precision}`、`${scale}`、`${charOctetLength}`、`${isAutoIncrement}` 会在运行时按列信息求值；`<any>` 表示保留原类型，`<not_support>` 表示不支持该类型。
- 实际转换时：dev 端按「dev 方言 → test 方言」查表，test 端按「test 方言 → test 方言」查表。
:::

## mysql

### mysql → mysql

共 38 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int ${isAutoIncrement ? 'auto_increment': ''}` |
| `integer` | `int ${isAutoIncrement ? 'auto_increment': ''}` |
| `int unsigned` | `int unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `integer unsigned` | `int unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `tinyint` | `tinyint ${isAutoIncrement ? 'auto_increment': ''}` |
| `tinyint unsigned` | `tinyint unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `smallint` | `smallint ${isAutoIncrement ? 'auto_increment': ''}` |
| `smallint unsigned` | `smallint unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `mediumint` | `mediumint ${isAutoIncrement ? 'auto_increment': ''}` |
| `mediumint unsigned` | `mediumint unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `bigint` | `bigint ${isAutoIncrement ? 'auto_increment': ''}` |
| `bigint unsigned` | `bigint unsigned ${isAutoIncrement ? 'auto_increment': ''}` |
| `float` | `float` |
| `double` | `double` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time${precision gt 0 ? '(' + precision + ')' : ''}` |
| `year` | `year` |
| `timestamp` | `timestamp${precision gt 0 ? '(' + precision + ')' : ''}` |
| `datetime` | `datetime${precision gt 0 ? '(' + precision + ')' : ''}` |
| `bit` | `bit(${precision})` |
| `binary` | `binary(${precision})` |
| `varbinary` | `varbinary(${precision})` |
| `tinyblob` | `tinyblob` |
| `blob` | `blob` |
| `mediumblob` | `mediumblob` |
| `longblob` | `longblob` |
| `char` | `char(${precision})` |
| `varchar` | `varchar(${precision})` |
| `tinytext` | `tinytext` |
| `text` | `text` |
| `mediumtext` | `mediumtext` |
| `longtext` | `longtext` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `<any>` | `<any>` |

### mysql → oracle

共 38 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int unsigned` | `int` |
| `integer unsigned` | `int` |
| `tinyint` | `number(3)` |
| `tinyint unsigned` | `number(4)` |
| `smallint` | `smallint` |
| `smallint unsigned` | `smallint` |
| `mediumint` | `number(7)` |
| `mediumint unsigned` | `number(8)` |
| `bigint` | `numeric(19)` |
| `bigint unsigned` | `numeric(20)` |
| `float` | `real` |
| `double` | `binary_double` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `timestamp(${precision})` |
| `year` | `varchar(4)` |
| `timestamp` | `timestamp(${precision})` |
| `datetime` | `timestamp(${precision})` |
| `bit` | `raw(${precision})` |
| `binary` | `raw(${precision})` |
| `varbinary` | `raw(${precision})` |
| `tinyblob` | `blob` |
| `blob` | `blob` |
| `mediumblob` | `blob` |
| `longblob` | `blob` |
| `char` | `char(${precision} char)` |
| `varchar` | `varchar2(${precision} char)` |
| `tinytext` | `clob` |
| `text` | `clob` |
| `mediumtext` | `clob` |
| `longtext` | `clob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `<any>` | `<not_support>` |

### mysql → postgresql

共 38 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `${isAutoIncrement ? 'serial': 'int'}` |
| `integer` | `${isAutoIncrement ? 'serial': 'int'}` |
| `int unsigned` | `${isAutoIncrement ? 'bigserial': 'bigint'}` |
| `integer unsigned` | `${isAutoIncrement ? 'bigserial': 'bigint'}` |
| `tinyint` | `${isAutoIncrement ? 'serial': 'smallint'}` |
| `tinyint unsigned` | `${isAutoIncrement ? 'serial': 'smallint'}` |
| `smallint` | `${isAutoIncrement ? 'smallserial': 'smallint'}` |
| `smallint unsigned` | `${isAutoIncrement ? 'serial': 'int'}` |
| `mediumint` | `${isAutoIncrement ? 'serial': 'int'}` |
| `mediumint unsigned` | `${isAutoIncrement ? 'bigserial': 'bigint'}` |
| `bigint` | `${isAutoIncrement ? 'bigserial': 'bigint'}` |
| `bigint unsigned` | `${isAutoIncrement ? 'bigserial': 'numeric(20)'}` |
| `float` | `real` |
| `double` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time(${precision})` |
| `year` | `varchar(4)` |
| `timestamp` | `timestamp(${precision})` |
| `datetime` | `timestamp(${precision})` |
| `bit` | `bit(${precision})` |
| `binary` | `bytea` |
| `varbinary` | `bytea` |
| `tinyblob` | `bytea` |
| `blob` | `bytea` |
| `mediumblob` | `bytea` |
| `longblob` | `bytea` |
| `char` | `varchar(${precision})` |
| `varchar` | `varchar(${precision})` |
| `tinytext` | `text` |
| `text` | `text` |
| `mediumtext` | `text` |
| `longtext` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `jsonb` |
| `<any>` | `<not_support>` |

### mysql → kingbase

共 38 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int unsigned` | `int` |
| `integer unsigned` | `int` |
| `tinyint` | `number(3)` |
| `tinyint unsigned` | `number(4)` |
| `smallint` | `smallint` |
| `smallint unsigned` | `smallint` |
| `mediumint` | `number(7)` |
| `mediumint unsigned` | `number(8)` |
| `bigint` | `numeric(19)` |
| `bigint unsigned` | `numeric(20)` |
| `float` | `real` |
| `double` | `binary_double` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `timestamp(${precision})` |
| `year` | `varchar(4)` |
| `timestamp` | `timestamp(${precision})` |
| `datetime` | `timestamp(${precision})` |
| `bit` | `raw(${precision})` |
| `binary` | `raw(${precision})` |
| `varbinary` | `raw(${precision})` |
| `tinyblob` | `blob` |
| `blob` | `blob` |
| `mediumblob` | `blob` |
| `longblob` | `blob` |
| `char` | `char(${precision} char)` |
| `varchar` | `varchar2(${precision} char)` |
| `tinytext` | `clob` |
| `text` | `clob` |
| `mediumtext` | `clob` |
| `longtext` | `clob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `<any>` | `<not_support>` |

## oracle

### oracle → mysql

共 32 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `smallint` | `smallint` |
| `float` | `float` |
| `binary_float` | `float` |
| `binary_double` | `double` |
| `real` | `float` |
| `double precision` | `double` |
| `number` | `${precision gt 0 ? 'decimal(' + precision + ', ' + (scale gt 0 ?  scale : 0) + ')' : 'double'}` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `datetime` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp with local time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision})` |
| `blob` | `blob` |
| `raw` | `varbinary(${precision})` |
| `long raw` | `longblob` |
| `char` | `char(${precision})` |
| `nchar` | `char(${precision})` |
| `nchar2` | `char(${precision})` |
| `varchar` | `varchar(${precision})` |
| `varchar2` | `varchar(${precision})` |
| `nvarchar` | `varchar(${precision})` |
| `nvarchar2` | `varchar(${precision})` |
| `clob` | `longtext` |
| `nclob` | `longtext` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `xmltype` | `text` |
| `<any>` | `<not_support>` |

### oracle → oracle

共 32 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `smallint` | `smallint` |
| `float` | `float` |
| `binary_float` | `binary_float` |
| `binary_double` | `binary_double` |
| `real` | `real` |
| `double precision` | `double precision` |
| `number` | `${precision gt 0 ? 'number(' + precision + (scale gt 0 ? ', ' + scale : '') + ')' : 'number'}` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp with local time zone` | `timestamp(${precision}) with local time zone` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `blob` | `blob` |
| `raw` | `raw(${precision})` |
| `long raw` | `long raw` |
| `char` | `char(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar2` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar2` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar2` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `clob` | `clob` |
| `nclob` | `nclob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `xmltype` | `xmltype` |
| `<any>` | `<any>` |

### oracle → postgresql

共 32 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `smallint` | `smallint` |
| `float` | `real` |
| `binary_float` | `real` |
| `binary_double` | `double precision` |
| `real` | `real` |
| `double precision` | `double precision` |
| `number` | `${precision gt 0 ? 'decimal(' + precision + ', ' + (scale gt 0 ?  scale : 0) + ')' : 'double precision'}` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp with local time zone` | `timestamp(${precision}) with time zone` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `blob` | `bytea` |
| `raw` | `bytea` |
| `long raw` | `bytea` |
| `char` | `char(${precision})` |
| `nchar` | `char(${precision})` |
| `nchar2` | `char(${precision})` |
| `varchar` | `varchar(${precision})` |
| `varchar2` | `varchar(${precision})` |
| `nvarchar` | `varchar(${precision})` |
| `nvarchar2` | `varchar(${precision})` |
| `clob` | `text` |
| `nclob` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `jsonb` |
| `xmltype` | `xml` |
| `<any>` | `<not_support>` |

### oracle → kingbase

共 32 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `smallint` | `smallint` |
| `float` | `float` |
| `binary_float` | `binary_float` |
| `binary_double` | `binary_double` |
| `real` | `real` |
| `double precision` | `double precision` |
| `number` | `${precision gt 0 ? 'number(' + precision + (scale gt 0 ? ', ' + scale : '') + ')' : 'number'}` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp with local time zone` | `timestamp(${precision}) with local time zone` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `blob` | `blob` |
| `raw` | `raw(${precision})` |
| `long raw` | `long raw` |
| `char` | `char(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar2` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar2` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar2` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `clob` | `clob` |
| `nclob` | `nclob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `xmltype` | `xmltype` |
| `<any>` | `<any>` |

## postgresql

### postgresql → mysql

共 45 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `real` | `float` |
| `float4` | `float` |
| `double precision` | `double` |
| `float8` | `double` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision})` |
| `timetz` | `time(${precision})` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision})` |
| `timestamptz` | `timestamp(${precision})` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision})` |
| `varbit` | `bit(${precision})` |
| `bytea` | `blob` |
| `char` | `char(${precision})` |
| `character` | `char(${precision})` |
| `bpchar` | `char(${precision})` |
| `character varying` | `varchar(${precision})` |
| `varchar` | `varchar(${precision})` |
| `text` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `varchar(36)` |
| `xml` | `text` |
| `serial` | `int auto_increment` |
| `serial4` | `int auto_increment` |
| `bigserial` | `int auto_increment` |
| `serial8` | `int auto_increment` |
| `smallserial` | `smallint auto_increment` |
| `serial2` | `smallint auto_increment` |
| `<any>` | `<not_support>` |

### postgresql → oracle

共 45 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `decimal(20, 0)` |
| `int8` | `decimal(20, 0)` |
| `real` | `real` |
| `float4` | `real` |
| `double precision` | `double precision` |
| `float8` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `timestamp(${precision})` |
| `time without time zone` | `timestamp(${precision})` |
| `time with time zone` | `timestamp(${precision}) with time zone` |
| `timetz` | `timestamp(${precision}) with time zone` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `raw(${precision})` |
| `bit varying` | `raw(${precision})` |
| `varbit` | `raw(${precision})` |
| `bytea` | `blob` |
| `char` | `char(${precision} char)` |
| `character` | `char(${precision} char)` |
| `bpchar` | `char(${precision} char)` |
| `character varying` | `varchar2(${precision} char)` |
| `varchar` | `varchar2(${precision} char)` |
| `text` | `clob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `varchar2(36)` |
| `xml` | `xmltype` |
| `serial` | `<not_support>` |
| `serial4` | `<not_support>` |
| `bigserial` | `<not_support>` |
| `serial8` | `<not_support>` |
| `smallserial` | `<not_support>` |
| `serial2` | `<not_support>` |
| `<any>` | `<not_support>` |

### postgresql → postgresql

共 45 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `real` | `real` |
| `float4` | `real` |
| `double precision` | `double precision` |
| `float8` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision}) with time zone` |
| `timetz` | `time(${precision}) with time zone` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision}) varying` |
| `varbit` | `bit(${precision}) varying` |
| `bytea` | `bytea` |
| `char` | `char(${precision})` |
| `character` | `char(${precision})` |
| `bpchar` | `bpchar(${precision})` |
| `character varying` | `varchar(${precision})` |
| `varchar` | `varchar(${precision})` |
| `text` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `uuid` |
| `xml` | `xml` |
| `serial` | `serial` |
| `serial4` | `serial` |
| `bigserial` | `bigserial` |
| `serial8` | `bigserial` |
| `smallserial` | `smallserial` |
| `serial2` | `smallserial` |
| `<any>` | `<any>` |

### postgresql → kingbase

共 45 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `real` | `real` |
| `float4` | `real` |
| `double precision` | `double precision` |
| `float8` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision}) with time zone` |
| `timetz` | `time(${precision}) with time zone` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision}) varying` |
| `varbit` | `bit(${precision}) varying` |
| `bytea` | `bytea` |
| `char` | `char(${precision})` |
| `character` | `char(${precision})` |
| `bpchar` | `bpchar(${precision})` |
| `character varying` | `varchar(${precision})` |
| `varchar` | `varchar(${precision})` |
| `text` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `uuid` |
| `xml` | `xml` |
| `serial` | `serial` |
| `serial4` | `serial` |
| `bigserial` | `bigserial` |
| `serial8` | `bigserial` |
| `smallserial` | `smallserial` |
| `serial2` | `smallserial` |
| `<any>` | `<any>` |

## kingbase

### kingbase → mysql

共 71 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `real` | `float` |
| `float4` | `float` |
| `double precision` | `double` |
| `float8` | `double` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `datetime` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision})` |
| `timetz` | `time(${precision})` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision})` |
| `timestamptz` | `timestamp(${precision})` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision})` |
| `varbit` | `bit(${precision})` |
| `bytea` | `blob` |
| `char` | `char(${precision})` |
| `character` | `char(${precision})` |
| `bpchar` | `char(${precision})` |
| `character varying` | `varchar(${precision})` |
| `varchar` | `varchar(${precision})` |
| `text` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `varchar(36)` |
| `xml` | `text` |
| `serial` | `int auto_increment` |
| `serial4` | `int auto_increment` |
| `bigserial` | `int auto_increment` |
| `serial8` | `int auto_increment` |
| `smallserial` | `smallint auto_increment` |
| `serial2` | `smallint auto_increment` |
| `<any>` | `<not_support>` |
| `float` | `float` |
| `binary_float` | `float` |
| `binary_double` | `double` |
| `number` | `${precision gt 0 ? 'decimal(' + precision + ', ' + (scale gt 0 ?  scale : 0) + ')' : 'double'}` |
| `timestamp with local time zone` | `timestamp(${precision})` |
| `blob` | `blob` |
| `raw` | `varbinary(${precision})` |
| `long raw` | `longblob` |
| `nchar` | `char(${precision})` |
| `nchar2` | `char(${precision})` |
| `varchar2` | `varchar(${precision})` |
| `nvarchar` | `varchar(${precision})` |
| `nvarchar2` | `varchar(${precision})` |
| `clob` | `longtext` |
| `nclob` | `longtext` |
| `xmltype` | `text` |
| `charbyte` | `char(${precision})` |
| `ncharbyte` | `char(${precision})` |
| `nchar2byte` | `char(${precision})` |
| `varcharbyte` | `varchar(${precision})` |
| `varchar2byte` | `varchar(${precision})` |
| `nvarcharbyte` | `varchar(${precision})` |
| `nvarchar2byte` | `varchar(${precision})` |
| `bpcharbyte` | `char(${precision})` |
| `bpchar2` | `char(${precision})` |
| `bpchar2byte` | `char(${precision})` |

### kingbase → oracle

共 71 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `decimal(20, 0)` |
| `int8` | `decimal(20, 0)` |
| `real` | `real` |
| `float4` | `real` |
| `double precision` | `double precision` |
| `float8` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `timestamp(${precision})` |
| `time without time zone` | `timestamp(${precision})` |
| `time with time zone` | `timestamp(${precision}) with time zone` |
| `timetz` | `timestamp(${precision}) with time zone` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `raw(${precision})` |
| `bit varying` | `raw(${precision})` |
| `varbit` | `raw(${precision})` |
| `bytea` | `blob` |
| `char` | `char(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `character` | `char(${precision} char)` |
| `bpchar` | `char(${precision} char)` |
| `character varying` | `varchar2(${precision} char)` |
| `varchar` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `text` | `clob` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `varchar2(36)` |
| `xml` | `xmltype` |
| `serial` | `<not_support>` |
| `serial4` | `<not_support>` |
| `bigserial` | `<not_support>` |
| `serial8` | `<not_support>` |
| `smallserial` | `<not_support>` |
| `serial2` | `<not_support>` |
| `<any>` | `<any>` |
| `float` | `float` |
| `binary_float` | `binary_float` |
| `binary_double` | `binary_double` |
| `number` | `${precision gt 0 ? 'number(' + precision + (scale gt 0 ? ', ' + scale : '') + ')' : 'number'}` |
| `timestamp with local time zone` | `timestamp(${precision}) with local time zone` |
| `blob` | `blob` |
| `raw` | `raw(${precision})` |
| `long raw` | `long raw` |
| `nchar` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar2` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar2` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar2` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `clob` | `clob` |
| `nclob` | `nclob` |
| `xmltype` | `xmltype` |
| `charbyte` | `char(${precision} byte)` |
| `ncharbyte` | `nchar2(${precision} byte)` |
| `nchar2byte` | `nchar2(${precision} byte)` |
| `varcharbyte` | `varchar2(${precision} byte)` |
| `varchar2byte` | `varchar2(${precision} byte)` |
| `nvarcharbyte` | `nvarchar2(${precision} byte)` |
| `nvarchar2byte` | `nvarchar2(${precision} byte)` |
| `bpcharbyte` | `bpchar(${precision} byte)` |
| `bpchar2` | `bpchar(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `bpchar2byte` | `bpchar(${precision} byte)` |

### kingbase → postgresql

共 71 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `smallint` | `smallint` |
| `float` | `real` |
| `binary_float` | `real` |
| `binary_double` | `double precision` |
| `real` | `real` |
| `double precision` | `double precision` |
| `number` | `${precision gt 0 ? 'decimal(' + precision + ', ' + (scale gt 0 ?  scale : 0) + ')' : 'double precision'}` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp with local time zone` | `timestamp(${precision}) with time zone` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `blob` | `bytea` |
| `raw` | `bytea` |
| `long raw` | `bytea` |
| `char` | `char(${precision})` |
| `nchar` | `char(${precision})` |
| `nchar2` | `char(${precision})` |
| `varchar` | `varchar(${precision})` |
| `varchar2` | `varchar(${precision})` |
| `nvarchar` | `varchar(${precision})` |
| `nvarchar2` | `varchar(${precision})` |
| `clob` | `text` |
| `nclob` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `xmltype` | `xml` |
| `<any>` | `<any>` |
| `int4` | `int` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `float4` | `real` |
| `float8` | `double precision` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision}) with time zone` |
| `timetz` | `time(${precision}) with time zone` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision}) varying` |
| `varbit` | `bit(${precision}) varying` |
| `bytea` | `bytea` |
| `character` | `char(${precision})` |
| `bpchar` | `bpchar(${precision})` |
| `character varying` | `varchar(${precision})` |
| `text` | `text` |
| `jsonb` | `json` |
| `uuid` | `uuid` |
| `xml` | `xml` |
| `serial` | `serial` |
| `serial4` | `serial` |
| `bigserial` | `bigserial` |
| `serial8` | `bigserial` |
| `smallserial` | `smallserial` |
| `serial2` | `smallserial` |
| `charbyte` | `char(${precision})` |
| `ncharbyte` | `char(${precision})` |
| `nchar2byte` | `char(${precision})` |
| `varcharbyte` | `varchar(${precision})` |
| `varchar2byte` | `varchar(${precision})` |
| `nvarcharbyte` | `varchar(${precision})` |
| `nvarchar2byte` | `varchar(${precision})` |
| `bpcharbyte` | `bpchar(${precision})` |
| `bpchar2` | `bpchar(${precision})` |
| `bpchar2byte` | `bpchar(${precision})` |

### kingbase → kingbase

共 71 项。

| 源类型 | 目标类型模板 |
| --- | --- |
| `int` | `int` |
| `integer` | `int` |
| `int4` | `int` |
| `smallint` | `smallint` |
| `int2` | `smallint` |
| `bigint` | `bigint` |
| `int8` | `bigint` |
| `real` | `real` |
| `float4` | `real` |
| `double precision` | `double precision` |
| `float8` | `double precision` |
| `decimal` | `decimal(${precision}, ${scale})` |
| `numeric` | `decimal(${precision}, ${scale})` |
| `date` | `date` |
| `time` | `time(${precision})` |
| `time without time zone` | `time(${precision})` |
| `time with time zone` | `time(${precision}) with time zone` |
| `timetz` | `time(${precision}) with time zone` |
| `timestamp` | `timestamp(${precision})` |
| `timestamp without time zone` | `timestamp(${precision})` |
| `timestamp with time zone` | `timestamp(${precision}) with time zone` |
| `timestamptz` | `timestamp(${precision}) with time zone` |
| `bit` | `bit(${precision})` |
| `bit varying` | `bit(${precision}) varying` |
| `varbit` | `bit(${precision}) varying` |
| `bytea` | `bytea` |
| `char` | `char(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `character` | `char(${precision})` |
| `bpchar` | `bpchar(${precision})` |
| `character varying` | `varchar(${precision})` |
| `varchar` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `text` | `text` |
| `bool` | `boolean` |
| `boolean` | `boolean` |
| `json` | `json` |
| `jsonb` | `json` |
| `uuid` | `uuid` |
| `xml` | `xml` |
| `serial` | `serial` |
| `serial4` | `serial` |
| `bigserial` | `bigserial` |
| `serial8` | `bigserial` |
| `smallserial` | `smallserial` |
| `serial2` | `smallserial` |
| `<any>` | `<any>` |
| `float` | `float` |
| `binary_float` | `binary_float` |
| `binary_double` | `binary_double` |
| `number` | `${precision gt 0 ? 'number(' + precision + (scale gt 0 ? ', ' + scale : '') + ')' : 'number'}` |
| `timestamp with local time zone` | `timestamp(${precision}) with local time zone` |
| `blob` | `blob` |
| `raw` | `raw(${precision})` |
| `long raw` | `long raw` |
| `nchar` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nchar2` | `nchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `varchar2` | `varchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `nvarchar2` | `nvarchar2(${precision} ${precision eq charOctetLength ? 'byte' : 'char'})` |
| `clob` | `clob` |
| `nclob` | `nclob` |
| `xmltype` | `xmltype` |
| `charbyte` | `char(${precision} byte)` |
| `ncharbyte` | `nchar2(${precision} byte)` |
| `nchar2byte` | `nchar2(${precision} byte)` |
| `varcharbyte` | `varchar2(${precision} byte)` |
| `varchar2byte` | `varchar2(${precision} byte)` |
| `nvarcharbyte` | `nvarchar2(${precision} byte)` |
| `nvarchar2byte` | `nvarchar2(${precision} byte)` |
| `bpcharbyte` | `bpchar(${precision} byte)` |
| `bpchar2` | `bpchar2(${precision} char)` |
| `bpchar2byte` | `bpchar2(${precision} byte)` |
