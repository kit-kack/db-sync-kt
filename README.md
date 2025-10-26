# 数据库增量脚本生成工具

> 下面介绍运行本项目的几种方式

### 1.无web界面
- 在`resources`新建一个`sync-xxx.yml`配置文件
- 新建一个测试类运行下面代码即可
```kotlin
DbKits.execute("xxx") {  // xxx 为对应的上述配置文件的后缀部分
    it.syncStructureAndData()
}
```



### 2.web界面（不分离形式）
- 直接点击运行`Application`类即可
> 项目会自动打包编译前端web项目，将产物复制至后端项目的`resources/static`运行时目录



### 3.web界面（分开运行）
- 编辑`build.gradle.kts`文件来禁用插件
```kotlin
configure<WebResourceEmbedExtension>{
    disabled = true
}
```
- 后端依旧点击运行`Application`即可
- 前端web项目：需要创建一个`.env.development`文件来指定后端项目地址
```properties
VITE_APP_URL=http://localhost:8080
```