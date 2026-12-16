plugins {
	id("java-library")
	alias(libs.plugins.lombok)
	alias(libs.plugins.shadow)
	alias(libs.plugins.run.paper)
}

repositories {
	mavenCentral()
	maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
	compileOnly(libs.lombok)
	annotationProcessor(libs.lombok)
	compileOnly(libs.paper.api)

	testCompileOnly(libs.lombok)
	testAnnotationProcessor(libs.lombok)
}

java {
	toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
	build {
		dependsOn(shadowJar)
	}

	runServer {
		minecraftVersion(libs.versions.minecraft.get())
		jvmArgs("-Xms2G", "-Xmx2G", "-Dcom.mojang.eula.agree=true")
	}

	processResources {
		val props = mapOf("version" to version)
		filesMatching("plugin.yml") {
			expand(props)
		}
	}
}
