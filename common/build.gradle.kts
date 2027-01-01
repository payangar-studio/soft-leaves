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
    "clientCompileOnly"("maven.modrinth:iris:1.11.4+26.1-fabric")
    // It has no API that tells when it displays a mesh: a mixin does.
    "clientCompileOnly"("maven.modrinth:sodium:mc26.1.2-0.9.4-fabric")
}
