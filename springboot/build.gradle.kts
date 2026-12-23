plugins {
    `java-library`
    id("org.springframework.boot") version "4.1.2"
    id("io.spring.dependency-management") version "1.1.7"
    `maven-publish`
}

dependencies {
    api(project(":core"))
    api(project(":kraftpulse-ui"))
    implementation(project(":sql-sniffer"))
    compileOnly(project(":sqlite"))

    compileOnly("org.springframework.boot:spring-boot-starter-webmvc")
    compileOnly("io.micrometer:micrometer-observation")
    implementation("io.micrometer:micrometer-core")
    compileOnly("io.opentelemetry.instrumentation:opentelemetry-spring-boot-starter:2.9.0")
    compileOnly("com.fasterxml.jackson.core:jackson-databind:2.20.0")

    compileOnly("org.springframework.data:spring-data-commons")
    compileOnly("org.springframework:spring-tx")
    compileOnly("org.springframework:spring-aop")
    compileOnly("org.springframework.boot:spring-boot-starter-aspectj")
    compileOnly("org.springframework.boot:spring-boot-restclient")

    compileOnly("org.springframework.boot:spring-boot-starter-validation")
    compileOnly("org.springframework.boot:spring-boot-starter-security")
    compileOnly("org.springframework.boot:spring-boot-starter-actuator")

    compileOnly("org.springframework.boot:spring-boot-starter-webflux")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
}

java {
    withSourcesJar()
    withJavadocJar()
}

// This is a library, not an application: no executable jar.
tasks.bootJar { enabled = false }
tasks.jar {
    enabled = true
    archiveClassifier.set("")
}

tasks.javadoc {
    isFailOnError = false
    (options as StandardJavadocDocletOptions).apply {
        addBooleanOption("Xdoclint:none", true)
        addStringOption("Xwerror", "false")
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kraftpulse-springboot-starter"

            pom {
                name.set("KraftPulse Spring Boot")
                description.set("Spring Boot integration for KraftPulse observability")
                url.set("https://bowerzlabs.com")

                licenses {
                    license {
                        name.set("Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                    }
                }

                developers {
                    developer {
                        organization.set("BowerzLabs")
                    }
                }
            }
        }
    }

    repositories {
        mavenLocal()
    }
}