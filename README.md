# 数据库增量脚本生成工具

> 下面介绍运行本项目的几种方式

### 1.无web界面

> 🎯 在`ds-core`目录下新建测试配置类即可

- 在测试目录下`resources`新建一个`sync-xxx.yml`配置文件
- 新建一个测试类运行下面代码即可

```kotlin
DbKits.execute("xxx") {  // xxx 为对应的上述配置文件的后缀部分
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}
```

### 2.web界面（前后端一体化运行）

> 🎯 新建本地配置文件，运行`ds-web-back`项目

- 新建`application-local.yml`本地配置文件配置管理员信息

```yaml
spring:
     datasource: # 使用H2数据库提供配置存储
          driver-class-name: org.h2.Driver
          url: jdbc:h2:file:${user.dir}/h2/db-sync;MODE=MySQL
          username: sa
          password: pwd
     sql:
          init:
               schema-locations:
                    - classpath:db/schema-${db-sync.schema}.sql
               mode: always
               encoding: UTF-8
db-sync:
     schema: mysql
     superadmin: # 超级管理员用户
          username: ... # 用户名
          password: ... # 密码
     jwt-secret-key: ... # JWT密钥
```

- 直接点击运行`Application`类即可

> 注意：
> 1. 后续打包请使用`gradle :ds-web-back:shadowJar`进行打包，对应IDEA gradle工具右侧的`ds-web-back`>`build`>`shadowJar`
     命令 (项目会自动打包编译前端web项目，将产物复制至后端项目的`resources/static`运行时目录)
>
> 2. `application-local.yml`本地配置文件不会打进jar包中，部署时可随时外部提供

### 3.web界面（前后端分开单独运行）

> 🎯 新建本地配置文件，运行`ds-web-back`项目

- 编辑`build.gradle.kts`文件来禁用插件

```kotlin
configure<WebResourceEmbedExtension> {
    disabled = true
}
```

- 后端运行同上面不分离形式
- 前端web项目：需要创建一个`.env.development`文件

```properties
# 指定后端服务地址
VITE_APP_URL=http://localhost:8080
```