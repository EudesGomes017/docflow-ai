plugins {
    java
    jacoco
    checkstyle
    pmd
    id("com.github.spotbugs") version "6.5.15"
    id("org.cyclonedx.bom") version "3.6.1"
    id("org.springframework.boot") version "4.2.1"
    id("com.google.cloud.tools.jib") version "3.5.5"
}

group = "br.com.docflow"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

val pmdVersion = "7.30.0"
val cpdTool = configurations.create("cpdTool") {
    isCanBeConsumed = false
}

dependencies {
    add(cpdTool.name, "net.sourceforge.pmd:pmd-cli:$pmdVersion")
    add(cpdTool.name, "net.sourceforge.pmd:pmd-java:$pmdVersion")
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
    implementation(platform("org.springframework.modulith:spring-modulith-bom:2.2.0"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-liquibase")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.springframework.modulith:spring-modulith-api")

    testImplementation("org.springframework.boot:spring-boot-test")
    testImplementation("org.springframework:spring-test")
    testImplementation("org.springframework.modulith:spring-modulith-core")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testImplementation("com.tngtech.archunit:archunit:1.5.1")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

checkstyle {
    toolVersion = "14.5.0"
    configFile = file("config/checkstyle/checkstyle.xml")
}

tasks.withType<Checkstyle>().configureEach {
    maxHeapSize = "256m"
    reports {
        html.required = true
        xml.required = true
    }
}

pmd {
    toolVersion = pmdVersion
    ruleSets = emptyList()
    ruleSetFiles = files("config/pmd/ruleset.xml")
    threads = 1
}

tasks.withType<Pmd>().configureEach {
    maxHeapSize = "256m"
    reports {
        html.required = true
        xml.required = true
    }
}

spotbugs {
    toolVersion = "4.10.5"
    reportLevel = com.github.spotbugs.snom.Confidence.HIGH
    maxHeapSize = "256m"
}

tasks.withType<com.github.spotbugs.snom.SpotBugsTask>().configureEach {
    reports.maybeCreate("html").required = true
    reports.maybeCreate("xml").required = true
}

val cpdReport = layout.buildDirectory.file("reports/cpd/main.xml")
val cpdMain = tasks.register<JavaExec>("cpdMain") {
    group = "verification"
    description = "Reports duplicated Java code in main without blocking on duplication."
    classpath = cpdTool
    mainClass = "net.sourceforge.pmd.cli.PmdCli"
    javaLauncher = javaToolchains.launcherFor(java.toolchain)
    maxHeapSize = "256m"
    inputs.files(sourceSets.main.map { it.allJava })
    outputs.file(cpdReport)
    args("cpd", "--dir", "src/main/java", "--minimum-tokens", "100", "--format", "xml",
        "--report-file", cpdReport.get().asFile.absolutePath, "--no-fail-on-violation")
    doFirst {
        cpdReport.get().asFile.parentFile.mkdirs()
    }
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "384m"
    finalizedBy(tasks.jacocoTestReport)
}

jacoco {
    toolVersion = "0.8.14"
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        html.required = true
        xml.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.jacocoTestReport)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.81".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification, cpdMain)
}

tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs = listOf("runtimeClasspath")
}

tasks.bootRun {
    jvmArgs("-Duser.timezone=UTC")
}

jib {
    from {
        image = "eclipse-temurin:25-jre-ubi10-minimal@sha256:eb54ab9fe732eadbd68a10252d959cdc5be7bf568e3cb54f89fd8d9fedcf131c"
    }
    to {
        image = "docflow-backend:${project.version}"
    }
    containerizingMode = "exploded"
    setAllowInsecureRegistries(false)
    container {
        mainClass = "br.com.docflow.DocFlowApplication"
        user = "10001:10001"
        ports = listOf("8080")
        jvmFlags = listOf("-Duser.timezone=UTC", "-Xmx384m")
    }
}

val registryImage = providers.systemProperty("jib.to.image")
tasks.named("jib") {
    doFirst {
        check(registryImage.isPresent) {
            "Defina o destino do registry com -Djib.to.image. Para gerar a imagem local, use jibDockerBuild."
        }
    }
}
