plugins { id("net.neoforged.moddev") }

val mc = stonecutter.current.version
val loader = "neoforge"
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
    exclude("fabric.mod.json", "META-INF/mods.toml", "pack.mcmeta")
}

neoForge {
    enable {
        version = property("dep.loader") as String
        // Patch the compiled game instead of decompiling and recompiling it for every version.
        isDisableRecompilation = true
    }
    runs {
        register("client") { client() }
        register("server") { server(); programArgument("--nogui") }
    }
    mods { register("scp97") { sourceSet(sourceSets.main.get()) } }
}

tasks.jar { destinationDirectory = rootProject.layout.buildDirectory.dir("libs") }

tasks.jar { from(rootProject.file("LICENSE")) { rename { "LICENSE_scp97" } } }
