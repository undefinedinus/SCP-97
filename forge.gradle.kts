plugins {
    java
    id("net.minecraftforge.gradle")
}

val mc = stonecutter.current.version
val loader = "forge"
val selfTest = hasProperty("selftest")
val javaVersion = if (stonecutter.eval(mc, ">=26.1")) 25 else 21

version = "${property("mod_version")}+$mc-$loader"
group = property("mod_group") as String
base.archivesName = property("mod_id") as String

stonecutter { constants.match(loader, "fabric", "neoforge", "forge") }

sourceSets.main {
    java { for (other in listOf("fabric", "neoforge", "forge") - loader) exclude("**/platform/$other/**") }
    java { if (stonecutter.eval(mc, ">=26.4")) exclude("**/mixin/*Accessor.java") }
    java { if (!selfTest) exclude("**/dev/**") }
    // Forge looks for a mod's classes and resources in the same folder.
    val merged = layout.buildDirectory.dir("sourceSets/main")
    java.destinationDirectory = merged
    output.setResourcesDir(merged)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version, "mc" to mc, "java" to javaVersion,
        "loader_version" to project.property("dep.loader"),
        // 26.4 opened up everything these accessors reach.
        "client_mixins" to (listOf("RenderPipelinesAccessor", "SpecialModelRenderersAccessor").filter { stonecutter.eval(mc, "<26.4") } +
            listOf("dev.SelfTestClientMixin").filter { selfTest }).joinToString { "\"$it\"" },
        "dev_mixins" to if (selfTest) ", \"dev.SelfTestServerMixin\"" else ""
    )
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "META-INF/*.toml", "scp97.mixins.json")) { expand(props) }
    exclude("fabric.mod.json", "META-INF/neoforge.mods.toml")
}

minecraft {
    if (mc == "1.21.11") mappings("official", mc)
    runs {
        configureEach { workingDir = layout.projectDirectory.dir("run") }
        register("client") { args("--mixin.config", "scp97.mixins.json") }
        register("server") { args("--mixin.config", "scp97.mixins.json", "--nogui") }
    }
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
    mavenCentral()
}

dependencies { implementation(minecraft.dependency("net.minecraftforge:forge:$mc-${property("dep.loader")}")) }

tasks.jar { manifest.attributes("MixinConfigs" to "scp97.mixins.json") }

tasks.jar { destinationDirectory = rootProject.layout.buildDirectory.dir("libs") }

// Both write to the merged folder, and processResources clears out whatever it did not put there.
tasks.compileJava { mustRunAfter(tasks.processResources) }

tasks.jar { from(rootProject.file("LICENSE")) { rename { "LICENSE_scp97" } } }
