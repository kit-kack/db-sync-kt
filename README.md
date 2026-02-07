# 数据库增量脚本生成工具

> 下面介绍运行本项目的几种方式

### 1.无web界面
> 🎯 在`ds-core`目录下新建测试配置类即可

- 在测试目录下`resources`新建一个`sync-xxx.yml`配置文件
- 新建一个测试类运行下面代码即可
```kotlin
DbKits.execute("xxx") {  // xxx 为对应的上述配置文件的后缀部分
    it.useFileSqlStorage{
        syncStructureAndData()
    }
}
```



### 2.web界面（前后端一体化运行）
> 🎯 在`ds-web-back`目录下新建本地配置文件，并进行后续运行及打包
> 
> 注意：打包请使用`gradle :ds-web-back:shadowJar`进行打包，对应IDEA gradle工具右侧的`ds-web-back`>`build`>`shadowJar`命令
- 新建`application-local.yml`文件配置管理员访问url
```yaml
db-sync:
  superadmin: # 超级管理员用户
    username: ... # 用户名
    password: ... # 密码
  oauth:  # 可选：是否支持第三方OAuth平台认证，若不支持请删除此配置
    platform: gitlab # 第三方OAuth平台名称， 目前支持: github、gitlab、gitee，其他平台请实现OAuthPlatform类适配
    url: http://... # 第三方OAuth平台地址
    client_id: ... # 应用的client_id
    client_secret: ... # 应用的client_secret
    callback_url: ... #配置的回调地址 示例： http://[服务地址]/api/oauth/callback
```
- 直接点击运行`Application`类即可
> 项目会自动打包编译前端web项目，将产物复制至后端项目的`resources/static`运行时目录



### 3.web界面（前后端分开单独运行）
> 🎯 在`ds-web-back`目录下新建本地配置文件，并进行后续运行及打包
- 编辑`build.gradle.kts`文件来禁用插件
```kotlin
configure<WebResourceEmbedExtension>{
    disabled = true
}
```
- 后端运行同上面不分离形式
- 前端web项目：需要创建一个`.env.development`文件
```properties
# 指定后端服务地址
VITE_APP_URL=http://localhost:8080
# isolate mode下需要指定管理员访问地址(可选)
VITE_ADMIN_URL=/xxx
```