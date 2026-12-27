plugins {
    java
}

group = "id.menki"
version = "1.4.0-RC5"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(21)
    }

    processResources {
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    jar {
        archiveBaseName.set("CdrMoonFishing")
    }
}

// Run pure habitat regression checks during CI without a server or extra test libraries.
val verifyHabitatRules by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("id.menki.cdrmoonfishing.zone.FishingZoneChecks")
}
tasks.test {
    // FishingZoneChecks runs independently through JavaExec rather than JUnit.
    exclude("**/FishingZoneChecks.class")
}
tasks.check {
    dependsOn(verifyHabitatRules)
}

val verifyTransactions by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("id.menki.cdrmoonfishing.market.TransactionChecks")
}
tasks.test { exclude("**/TransactionChecks.class") }
tasks.check { dependsOn(verifyTransactions) }

val verifyGui by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("id.menki.cdrmoonfishing.ui.GuiChecks")
}
tasks.test { exclude("**/GuiChecks.class") }
tasks.check { dependsOn(verifyGui) }

val verifyProgress by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("id.menki.cdrmoonfishing.integration.ProgressChecks")
}
tasks.test { exclude("**/ProgressChecks.class") }
tasks.check { dependsOn(verifyProgress) }
