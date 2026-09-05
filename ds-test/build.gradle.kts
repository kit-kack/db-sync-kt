dependencies {
    api(project(":ds-core:ds-sync-kernel-starter"))
    api(project(":ds-core:ds-sync-ext-script"))

    runtimeOnly("cn.com.kingbase:kingbase8:8.6.0")
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("com.oracle.database.jdbc:ojdbc11")
    runtimeOnly("org.postgresql:postgresql")
}