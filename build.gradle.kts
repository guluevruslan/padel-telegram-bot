plugins {
    application
    jacoco
}

group = "padel"
version = "0.1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.telegram:telegrambots-longpolling:10.4.0")
    implementation("org.telegram:telegrambots-client:10.4.0")
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.23.1")
    implementation("org.slf4j:slf4j-simple:2.0.20")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.7")
}

application {
    mainClass = "padel.Main"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true")
}

val runtimeClasspath = configurations.named("runtimeClasspath")
val unpackRuntimeClasspath = {
    runtimeClasspath.get().map { file -> if (file.isDirectory) file else zipTree(file) }
}

val executableJar = tasks.register<Jar>("executableJar") {
    group = "build"
    description = "Builds build/padel-bot.jar with all dependencies"
    archiveFileName = "padel-bot.jar"
    destinationDirectory = layout.buildDirectory

    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    manifest {
        attributes(
            "Main-Class" to "padel.Main",
            "Multi-Release" to "true",
            "Enable-Native-Access" to "ALL-UNNAMED"
        )
    }

    from(sourceSets.main.get().output)

    from({ unpackRuntimeClasspath() }) {
        exclude("module-info.class")
        exclude("**/module-info.class")
        exclude("META-INF/*.SF")
        exclude("META-INF/*.RSA")
        exclude("META-INF/*.DSA")
        filesMatching("META-INF/services/**") {
            duplicatesStrategy = DuplicatesStrategy.FAIL
        }
    }
}

tasks.assemble {
    dependsOn(executableJar)
}

jacoco {
    toolVersion = "0.8.16"
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    dependsOn(executableJar)
    systemProperty("padel.executableJar", executableJar.flatMap { it.archiveFile }.get().asFile.absolutePath)
    finalizedBy(tasks.jacocoTestReport)
}

val coverageClasses = sourceSets.main.get().output.classesDirs.asFileTree.matching {
    include(
        "padel/domain/**",
        "padel/engine/**",
        "padel/session/**",
        "padel/storage/**",
        "padel/bot/**",
        "padel/card/**"
    )
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    classDirectories.setFrom(coverageClasses)
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    classDirectories.setFrom(coverageClasses)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.90".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
}
