plugins {
  java
  alias(libs.plugins.spring.boot)
  alias(libs.plugins.spring.dependency.management)
  alias(libs.plugins.spotless)
  jacoco
}

group = "dev.asyncluna"

val baseVersion = "1.0.0"

version = providers.gradleProperty("buildVersion").orElse(baseVersion).get()

description = "zenith-discord-bot"

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

// Sources contain literal Polish diacritics; never depend on the platform default encoding.
tasks.withType<JavaCompile> { options.encoding = "UTF-8" }

repositories {
  maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
  mavenCentral()
}

dependencyLocking { lockAllConfigurations() }

dependencies {
  implementation("org.springframework.boot:spring-boot-starter-actuator")
  implementation("org.springframework.boot:spring-boot-starter-data-mongodb-reactive")
  implementation("org.springframework.boot:spring-boot-starter-quartz")
  implementation("io.sentry:sentry-spring-boot-4-starter")
  implementation(libs.discord4j.core)
  implementation("org.springframework.boot:spring-boot-starter-webflux")
  compileOnly("org.projectlombok:lombok")
  developmentOnly("org.springframework.boot:spring-boot-devtools")
  annotationProcessor("org.projectlombok:lombok")
  annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
  testImplementation("org.springframework.boot:spring-boot-starter-data-mongodb-reactive-test")
  testImplementation("org.springframework.boot:spring-boot-starter-quartz-test")
  testImplementation(libs.testcontainers.junit.jupiter)
  testImplementation(libs.testcontainers.mongodb)
  testCompileOnly("org.projectlombok:lombok")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
  testAnnotationProcessor("org.projectlombok:lombok")
}

dependencyManagement {
  imports { mavenBom("io.sentry:sentry-bom:${libs.versions.sentry.get()}") }
  dependencies {
    // Spring Boot 4.2's BOM strictly pins reactor-extra 3.7.0, which removed the legacy
    // reactor.retry.* classes (Backoff, Jitter) that Discord4J 3.3.4 still references at
    // gateway login (NoClassDefFoundError: reactor/retry/Backoff). Pin back to 3.6.0, the
    // version resolved under Boot 4.0.x, until Discord4J ships a Reactor 3.9 build.
    dependency("io.projectreactor.addons:reactor-extra:3.6.0")
  }
}

tasks.withType<Test> {
  useJUnitPlatform()
  finalizedBy(tasks.named("jacocoTestReport"))
}

tasks.jacocoTestReport {
  dependsOn(tasks.test)
  reports {
    xml.required = true
    html.required = true
  }
}

tasks.jacocoTestCoverageVerification {
  dependsOn(tasks.test)
  violationRules {
    rule {
      limit {
        counter = "LINE"
        value = "COVEREDRATIO"
        minimum = "0.10".toBigDecimal()
      }
    }
  }
}

tasks.withType<AbstractArchiveTask>().configureEach {
  isPreserveFileTimestamps = false
  isReproducibleFileOrder = true
}

tasks.withType<Jar>().configureEach {
  manifest { attributes(mapOf("Implementation-Version" to project.version)) }
}

spotless {
  java {
    target("src/**/*.java")
    // Pinned formatter versions: a Spotless plugin bump alone must not reformat the codebase.
    // Bump these deliberately together with running spotlessApply.
    palantirJavaFormat("2.103.0")
    trimTrailingWhitespace()
    endWithNewline()
  }
  kotlinGradle {
    target("*.gradle.kts")
    ktfmt("0.65")
    trimTrailingWhitespace()
    endWithNewline()
  }
}
