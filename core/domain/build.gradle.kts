plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
sourceSets.test { resources.srcDir(rootProject.file("ml/fixtures")) }
dependencies {
    api(project(":core:model"))
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    testImplementation(kotlin("test-junit"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
