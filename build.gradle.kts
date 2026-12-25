import net.bichal.gradle.BichalModExtension
import net.bichal.gradle.gameRuns

// Shared build logic: bichal-build-logic's bichal.neoforge-mod (dependencies,
// resources, legal files, natives, buildAndCollect). Only what is specific to
// RetainUI belongs here.
plugins {
    id("bichal.neoforge-mod")
    idea
}

val modProps = extensions.getByType(BichalModExtension::class.java).props

// ---- Self-test: a game that compares the HUD with and without the mod, pixel by pixel, and times both ----
//
//   xvfb-run ./gradlew :1.21.1:runSelftest [-PselftestScenarios=chat,horse] [-PselftestIterations=500]
//       [-PselftestMods=<directories of jars, with commas>] [-PselftestSurvey=items,screens]
//       [-PselftestSkip=<starts of the ids of blocks not to open>] [-PselftestExperimental=true]
//
// With mods, what moves by itself in vanilla does not count. The survey goes through every item there is, and the
// screen of every block that has one.
// The report and the pictures go to versions/<version>/run-selftest.

val selftestDirectory = rootProject.file("versions/${modProps.currentVersion}/run-selftest")

val prepareSelftest = tasks.register("prepareSelftest") {
    val directory = selftestDirectory
    val mods = (findProperty("selftestMods") as String?)?.split(",")?.map(::File) ?: emptyList()
    doLast {
        directory.deleteRecursively()
        directory.mkdirs()
        mods.flatMap { it.listFiles { file -> file.extension == "jar" }!!.toList() }
            .forEach { it.copyTo(directory.resolve("mods/${it.name}"), overwrite = true) }
        directory.resolve("options.txt").writeText(
            "onboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\ntutorialStep:none\n" +
                "soundCategory_master:0.0\nrenderDistance:2\nsimulationDistance:5\nguiScale:2\n"
        )
    }
}

val checkSelftest = tasks.register("checkSelftest") {
    val report = selftestDirectory.resolve("retainui-selftest.txt")
    doLast {
        if (!report.isFile) throw GradleException("Self-test: no report in $report")
        val lines = report.readLines()
        lines.forEach(::println)
        if (!lines.first().endsWith(": PASS")) throw GradleException("Self-test failed: see $report")
    }
}

tasks.matching { it.name == "runSelftest" }.configureEach {
    dependsOn(prepareSelftest)
    finalizedBy(checkSelftest)
}

neoForge {
    gameRuns(project)
    runs.register("selftest") {
        client()
        gameDirectory.set(selftestDirectory)
        systemProperty("retainui.selftest", "true")
        listOf("Scenarios", "Iterations", "Survey", "Skip", "Experimental").forEach { option ->
            (findProperty("selftest$option") as String?)?.let { systemProperty("retainui.selftest.${option.lowercase()}", it) }
        }
        programArguments.addAll("--width", "854", "--height", "480")
    }
}
