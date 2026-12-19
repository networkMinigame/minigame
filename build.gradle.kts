plugins {
    application
    id("com.diffplug.spotless") version "8.12.0"
    id("net.ltgt.errorprone") version "5.2.0"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.slf4j:slf4j-api:2.0.20")
    implementation("ch.qos.logback:logback-classic:1.6.8")

    implementation("com.formdev:flatlaf:3.7.2")
    implementation("com.formdev:flatlaf-extras:3.7.2")
    implementation("com.formdev:flatlaf-intellij-themes:3.7.2")
    implementation("com.miglayout:miglayout-swing:11.5.2")
    implementation("tools.jackson.core:jackson-databind:3.2.4")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.7")

    errorprone("com.google.errorprone:error_prone_core:2.53.0")
}

tasks.test {
    useJUnitPlatform()
    // gradle.properties의 -Xmx는 Gradle 데몬 설정이라 테스트 JVM의 힙 한도는 여기서 정한다.
    maxHeapSize = "512m"
}

// IntelliJ가 Gradle로 main()을 실행할 때도 이 설정을 탄다. Windows 한국어 기본(코드 페이지 949)에서는
// 콘솔 출력이 MS949로 나가고 IntelliJ는 UTF-8로 읽어서 한글이 깨지므로, 어느 PC에서든 UTF-8로 고정한다.
tasks.withType<JavaExec>().configureEach {
    jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
    systemProperty("networkgame.log.level", "TRACE")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// build에 포함된 check가 spotlessCheck를 돌려서 CI에서 포맷이 틀리면 실패한다. 로컬에서는 spotlessApply로 고친다.
spotless {
    java {
        palantirJavaFormat("2.103.0")
    }
}

application {
    mainClass = "networkgame.client.ClientMain"
}

val protocol = sourceSets.create("protocol") {
    compileClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
}

tasks.register<JavaExec>("protocolDocs") {
    group = "documentation"
    description = "로컬에서 TCP 프로토콜 문서와 메시지 실행기를 연다."
    classpath = protocol.runtimeClasspath
    mainClass = "networkgame.server.ProtocolDocs"
    systemProperty("networkgame.log.level", "WARN")
}

tasks.processResources {
    from("docs/tutorial") {
        include("train-tutorial.png", "dodge-tutorial.png")
        into("tutorial")
    }
    from("resources") {
        include("map/shoulder-bash-arena-grass-v4.png", "map/lobby.png", "map/loading-noticeboard.png",
                "characters/round-cats/**/*_idle_*.png", "characters/round-cats/**/*_run_*.png",
                "characters/round-cats/**/*_stun_01.png", "characters/round-cats/player1/player1_stun_01_gray_50.png",
                "train/*.png", "train/layout.json", "lobby/*.png", "enemies/helmet-dog/*.png", "audio/**/*.wav")
    }
}
