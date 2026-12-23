dependencies {
    api(project(":ds-core:ds-sync-kernel-starter"))
    api(project(":ds-core:ds-sync-ext-script"))

    runtimeOnly(kit.kingbase8)
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("com.oracle.database.jdbc:ojdbc11")
    runtimeOnly("org.postgresql:postgresql")
}