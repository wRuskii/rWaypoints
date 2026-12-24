plugins {
	java
	kotlin("jvm") version "2.5.0"
	id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"
	id("net.fabricmc.fabric-loom-remap") version "1.19.7"
	id("ploceus") version "1.19.2"
	id("io.github.p03w.machete") version "2.0.1"
	id("io.freefair.lombok") version "9.0.0"
}

repositories {
	maven("https://maven.fabricmc.net")
	maven("https://maven.ornithemc.net/releases")
	exclusiveContent {
		forRepository { maven("https://repo.polyfrost.org/releases") }
		filter { includeGroupAndSubgroups("org.polyfrost") }
	}
	// official Apollo messages, only used by the tests
	exclusiveContent {
		forRepository { maven("https://us-central1-maven.pkg.dev/mw-lunarclient-maven-repo/public") }
		filter { includeGroup("com.lunarclient") }
	}
	google()
	mavenCentral()
}

val minecraftVersion = "1.8.9"
val osl = "0.22.2"

group = project.property("maven_group")!!
version = "${project.property("version")}+$minecraftVersion"
base.archivesName = project.property("archives_base_name").toString()

// OneClient / Ornithe current use Calamus intermediary generation 2
ploceus {
	setIntermediaryGeneration(2)
}

loom {
	mods {
		create("rwaypoints") {
			sourceSet("main")
		}
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$minecraftVersion")
	// OneConfig is provided at runtime by OneClient
	val oneconfig = project.property("oneconfig")
	for (module in listOf("config", "config-impl", "ui", "utils")) {
		compileOnly("org.polyfrost.oneconfig:$module:$oneconfig") { isTransitive = false }
	}
	compileOnly("org.polyfrost:polycompose-core:${project.property("polycompose")}") { isTransitive = false }
	compileOnly("org.jetbrains.kotlin:kotlin-stdlib:${project.property("kotlin")}")
	// the windows: OneConfig's screen class and its components (Compose)
	modCompileOnly("org.polyfrost.oneconfig:$minecraftVersion-ornithe:$oneconfig") { isTransitive = false }
	modCompileOnly("org.polyfrost:polycompose-$minecraftVersion-ornithe:${project.property("polycompose")}") { isTransitive = false }
	compileOnly("org.polyfrost.design:design-ui:${project.property("design")}")
	// Feather gen1 names re-keyed onto Calamus gen2 intermediary (see mappings/compose_mappings.py),
	// so the existing sources compile unchanged while the output targets gen2.
	mappings(files("mappings/feather-gen1-on-calamus-gen2.jar"))

	modImplementation("net.fabricmc:fabric-loader:${project.property("fabric_loader")}")

	ploceus.dependOsl(osl)

	implementation(include("org.joml:joml:1.10.8")!!)

	testImplementation(platform("org.junit:junit-bom:5.11.4"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testImplementation("com.lunarclient:apollo-protos:0.2.7")
}

// OneConfig for 1.8.9 is built for Java 25, which OneClient runs on; its components are for Java 21, like this mod
configurations.compileClasspath {
	attributes.attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 25)
}

configurations.configureEach {
	exclude("org.lwjgl.lwjgl")
	resolutionStrategy {
		dependencySubstitution {
			substitute(module("io.netty:netty-all:4.0.23.Final")).using(module("io.netty:netty-all:4.1.9.Final"))
		}
		force("io.netty:netty-all:4.1.9.Final")
	}
}

tasks.processResources {
	inputs.property("version", version)

	filesMatching("fabric.mod.json") {
		expand("version" to version)
	}
}

tasks.test {
	useJUnitPlatform()
	// Minecraft's log configuration writes to logs/ in the working directory
	workingDir = temporaryDir
}

tasks.withType(JavaCompile::class).configureEach {
	options.encoding = "UTF-8"
	options.release = 21
}

java {
	sourceCompatibility = JavaVersion.VERSION_21
	targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
	compilerOptions {
		jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
		// OneConfig marks its whole component API as experimental
		optIn.addAll("org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi", "org.polyfrost.design.ui.ExperimentalDesignUiApi")
	}
}
