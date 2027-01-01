plugins {
    id("mod.fabric")
}

repositories {
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
}

dependencies {
    // The client gametests put a shader pack in use.
    "gametestCompileOnly"("maven.modrinth:iris:1.12.5+26.4.1-fabric")
}
