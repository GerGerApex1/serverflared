import org.jetbrains.kotlin.gradle.utils.property

plugins {
	alias(libs.plugins.stonecutter)
	alias(libs.plugins.jsonlang.postprocess).apply(false)
	alias(libs.plugins.mod.publish.plugin).apply(false)
	alias(libs.plugins.kotlin.jvm).apply(false)
	alias(libs.plugins.devtools.ksp).apply(false)
	alias(libs.plugins.gradleup.shadow).apply(false)
}

//Illegal string version part; expected [a-zA-Z0-9_]:
//| spigot-modern
// wtf?
stonecutter active "1.16.1-spigot"

for (version in stonecutter.versions.map { it.version }.distinct()) tasks.register("publish$version") {
	group = "publishing"
	dependsOn(stonecutter.tasks.named("publishMods") { metadata.version == version && project.tasks.findByName("publishMods") != null })
}

stonecutter tasks {
	val ordering = versionComparator.thenComparingInt { task ->
		if (task.metadata.project.endsWith("fabric")) 1 else 0
	}

	listOf("publishModrinth", "publishCurseforge").forEach { taskName ->
		gradle.allprojects {
			if (project.tasks.findByName(taskName) != null) {
				order(taskName, ordering)
			}
		}
	}
}

stonecutter parameters {
	val parts = node.metadata.version.split("-")
	val pre1_16 = parts[0] == "1.8.8"
	constants.match(node.metadata.project.substringAfterLast('-'), "fabric", "neoforge", "forge", "spigot")
	filters.include("**/*.fsh", "**/*.vsh")
	swaps["mod_version"] = "\"" + property("mod.version") + "\";"
	swaps["mod_id"] = "\"" + property("mod.id") + "\";"
	swaps["mod_name"] = "\"" + property("mod.name") + "\";"
	swaps["mod_group"] = "\"" + property("mod.group") + "\";"
	swaps["mod_authors"] = "\"" + property("mod.authors") + "\";"
	swaps["mod_description"] = "\"" + property("mod.description") + "\";"
	swaps["mod_url"] = "\"" + property("mod.homepage_url") + "\";"

	swaps["minecraft"] = "\"" + node.metadata.version + "\";"
	constants["legacySpigot"] = pre1_16
	constants["release"] = property("mod.id") != "modtemplate"
}
