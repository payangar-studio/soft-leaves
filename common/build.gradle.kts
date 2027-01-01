plugins {
    id("mod.common")
}

repositories {
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
}

dependencies {
    // Libraries the shared code compiles against. No loader here: common sees vanilla Minecraft only.
    // Its API says whether a shader pack is in use, and is the same on both loaders.
    "clientCompileOnly"("maven.modrinth:iris:1.12.5+26.4.1-fabric")
}
