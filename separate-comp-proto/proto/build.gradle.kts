plugins {
    `java-gradle-plugin`
    kotlin("jvm") version "2.5.0-RC"
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

group = "org.jetbrains.kotlin.compiler.plugin.devkit"

version = "0.1"

repositories {
    mavenCentral()
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0-RC")
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:2.5.0-RC")
}

gradlePlugin {
    plugins {
        create("separateCompilationProto") {
            id = "org.jetbrains.kotlin.compiler.plugin.devkit.separate-compilation-proto"
            implementationClass = "separatecomp.proto.SeparateCompilationGradlePlugin"
        }
    }
}
