plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

extra["modVersion"] = providers.gradleProperty("version").get()

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}

tasks.test {
    useJUnitPlatform()
}
