import org.gradle.kotlin.dsl.build

plugins {
	id("mod-platform")
	alias(libs.plugins.gradleup.shadow)
	alias(libs.plugins.jvmdowngrader)
}

stonecutter {

}
java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(25))
	}
}

platform {
	loader.set(Loader.VELOCITY)
}
repositories {
	mavenCentral()
	maven("https://repo.codemc.org/repository/maven-public/")
	maven(url = "https://repo.papermc.io/repository/maven-public/") {
		name = "papermc"
	}
}
dependencies {
	common(project(":common"))
	compileOnly("com.velocitypowered:velocity-api:4.3.2-SNAPSHOT")
}
tasks.build {
	dependsOn(tasks.shadeDowngradedApi)
}
