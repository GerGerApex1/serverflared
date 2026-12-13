import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
	id("java")
}

abstract class GenerateBuildConstantsTask : DefaultTask() {
	@get:Input
	abstract val modId: Property<String>

	@get:Input
	abstract val modName: Property<String>

	@get:Input
	abstract val modVersion: Property<String>

	@get:Input
	abstract val modAuthor: Property<String>

	@get:Input
	abstract val modDescription: Property<String>

	@get:Input
	abstract val modUrl: Property<String>

	@get:OutputDirectory
	abstract val outputDir: DirectoryProperty

	@TaskAction
	fun generate() {
		val targetFile = outputDir.file("me/gergerapex1/serverflared/BuildConstants.java").get().asFile
		targetFile.parentFile.mkdirs()

		fun escapeJava(value: String): String =
			value.replace("\\", "\\\\").replace("\"", "\\\"")

		targetFile.writeText(
			"""
			package me.gergerapex1.serverflared;

			public final class BuildConstants {
				public static final String MOD_ID = "${escapeJava(modId.get())}";
				public static final String MOD_FRIENDLY_NAME = "${escapeJava(modName.get())}";
				public static final String MOD_VERSION = "${escapeJava(modVersion.get())}";
				public static final String MOD_AUTHOR = "${escapeJava(modAuthor.get())}";
				public static final String MOD_DESCRIPTION = "${escapeJava(modDescription.get())}";
				public static final String MOD_URL = "${escapeJava(modUrl.get())}";

				private BuildConstants() {}
			}
			""".trimIndent() + "\n"
		)
	}
}

val generateBuildConstants = tasks.register<GenerateBuildConstantsTask>("generateBuildConstants") {
	modId.set(providers.gradleProperty("mod.id").orElse("serverflared"))
	modName.set(providers.gradleProperty("mod.name").orElse("ServerFlared"))
	val baseVersion = providers.gradleProperty("mod.version").orElse("1.0.0")
	val channelTag = providers.gradleProperty("mod.channel_tag").orElse("")
	modVersion.set(baseVersion.zip(channelTag) { v, c ->
		if (v == "1.0.0" && c.isEmpty()) "1.0.0" else "$v$c"
	})
	modAuthor.set(providers.gradleProperty("mod.authors").orElse("GerGerAypex1"))
	modDescription.set(providers.gradleProperty("mod.description").orElse(""))
	modUrl.set(providers.gradleProperty("mod.homepage_url").orElse("https://github.com/gergerapex1/serverflared"))
	outputDir.set(layout.buildDirectory.dir("generated/sources/buildConstants/java/main"))
}

sourceSets.main {
	java.srcDir(generateBuildConstants)
}

group = "me.gergerapex1.serverflared"
version = "1.0.0"

repositories {
	mavenCentral()
}

java {
	sourceCompatibility = JavaVersion.VERSION_1_8
	targetCompatibility = JavaVersion.VERSION_1_8
}
dependencies {
	implementation(libs.jackson.core)
	implementation(libs.jackson.dataformat.yaml)
	implementation(libs.jackson.databind)
	implementation(libs.jackson.annotations)
	implementation(libs.snakeyaml)
	compileOnly(libs.slf4j.api)
}

tasks.test {
	useJUnitPlatform()
}
