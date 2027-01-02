import com.android.build.api.artifact.SingleArtifact
import java.io.ByteArrayOutputStream
import java.net.URI
import javax.inject.Inject
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
}

/**
 * Reads the server address for one kind of build from a Gradle property, and checks it, so that a
 * wrong address stops the build instead of reaching a phone.
 *
 * @param property name of the Gradle property, for example `spendcairn.serverUrl`.
 * @param default address to use when the property is not given.
 * @param schemes URL schemes that this kind of build allows.
 * @return the address, ready to be written into `BuildConfig`.
 * @throws IllegalArgumentException if the address is not a URL with an allowed scheme, a host and
 *   a final `/`.
 */
fun serverUrl(property: String, default: String, schemes: Set<String>): String {
    val url = providers.gradleProperty(property).getOrElse(default)
    val parsed = runCatching { URI(url) }.getOrNull()
    require(parsed?.scheme in schemes && parsed?.host != null && url.endsWith("/")) {
        "$property must start with ${schemes.joinToString(" or ") { "$it://" }}, name a host and end with /"
    }
    return url
}

/**
 * Reads the Web client ID of the Google Cloud project from the Gradle property
 * `spendcairn.googleClientId`, which is kept on the PC and not in Git.
 *
 * @return the client ID, or an empty text when the property is not given. Such a build cannot log
 *   in with Google.
 * @throws IllegalArgumentException if the value has characters that no client ID has.
 */
fun googleClientId(): String {
    val id = providers.gradleProperty("spendcairn.googleClientId").getOrElse("")
    require(id.matches(Regex("[A-Za-z0-9._-]*"))) {
        "spendcairn.googleClientId must be the client ID alone, without quotes or spaces"
    }
    return id
}

// The app's own signing key, which is on the owner's PC and never in Git (decision 0024 in
// spend-cairn). The two properties are set together, or neither, as in CI.
val keystoreFile = providers.gradleProperty("spendcairn.keystoreFile").orNull
val keystorePassword = providers.gradleProperty("spendcairn.keystorePassword").orNull
require((keystoreFile == null) == (keystorePassword == null)) {
    "Set both spendcairn.keystoreFile and spendcairn.keystorePassword, or neither"
}

android {
    namespace = "io.github.rj_4.spendcairn"
    // The installed SDK platform is 37.0.
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.rj_4.spendcairn"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${googleClientId()}\"")
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = keystorePassword
                keyAlias = "spendcairn"
                // A PKCS12 key store has one password, for the file and for the key in it.
                keyPassword = keystorePassword
            }
        }
    }

    buildTypes {
        // The test version. It installs next to the real one and uses the server on the PC.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            val url = serverUrl("spendcairn.testServerUrl", "http://10.0.2.2:8080/", setOf("http", "https"))
            buildConfigField("String", "SERVER_URL", "\"$url\"")
        }
        // The real version. The default address can never be resolved, so no real one is in Git.
        release {
            val url = serverUrl("spendcairn.serverUrl", "https://server.invalid/", setOf("https"))
            buildConfigField("String", "SERVER_URL", "\"$url\"")
            // Without the key the APK is built unsigned, which no phone installs. It is never
            // signed with a debug key, so an APK that installs has the app's own key.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Fakes that the unit tests and the UI tests share.
    sourceSets {
        listOf("test", "androidTest").forEach {
            getByName(it).kotlin.directories.add("src/sharedTest/java")
        }
    }

    testOptions {
        // The UI tests run with the device's animations off. With them on, a test waited about
        // 7 seconds after most changes of screen on the pipeline's emulator (API 34), which was
        // most of the test time.
        animationsDisabled = true
        managedDevices {
            localDevices {
                // The emulator that the pipeline creates for the UI tests. "aosp-atd" is a small
                // system image made for tests.
                create("pipeline") {
                    device = "Pixel 2"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }
}

/**
 * Fails the build unless the built real version allows HTTPS only. It reads the APK itself, so it
 * sees what libraries and other source sets merge into it. It follows the manifest to the network
 * security configuration that the manifest names, and checks every variant of that resource, such
 * as one for newer Android versions only. What it cannot read counts as a failure.
 */
abstract class CheckHttpsOnly : DefaultTask() {
    /** Folder that holds the built APK. */
    @get:InputDirectory
    abstract val apkFolder: DirectoryProperty

    /** The `aapt2` tool of the Android SDK, which reads compiled Android files. */
    @get:InputFile
    abstract val aapt2: RegularFileProperty

    /** Runs `aapt2`. Gradle provides it. */
    @get:Inject
    abstract val execOperations: ExecOperations

    /**
     * Checks every network security configuration that the APK's manifest can lead to.
     *
     * @throws GradleException if the real version could send plain HTTP.
     * @throws org.gradle.process.ProcessExecutionException if `aapt2` fails.
     */
    @TaskAction
    fun check() {
        val apk = apkFolder.get().asFile.listFiles().orEmpty().single { it.extension == "apk" }
        val files = configurationFiles(apk.path)
        files.forEach { checkConfiguration(apk.path, it) }
        logger.lifecycle("HTTPS only: checked ${files.size} network configuration(s) in ${apk.name}")
    }

    /**
     * Finds the files behind the resource that the manifest names as network security
     * configuration.
     *
     * @param apk path of the APK.
     * @return the path inside the APK of every variant of the resource.
     * @throws GradleException if the manifest names none, or a variant is not a file.
     * @throws org.gradle.process.ProcessExecutionException if `aapt2` fails.
     */
    private fun configurationFiles(apk: String): List<String> {
        val manifest = dump("dump", "xmltree", apk, "--file", "AndroidManifest.xml")
        val id = Regex("""android:networkSecurityConfig\(0x[0-9a-f]+\)=@(0x[0-9a-f]+)""")
            .find(manifest)?.groupValues?.get(1)
            ?: throw GradleException("The real version has no network security configuration.")

        // Under "resource <id> <name>" there is one line per variant: "(v31) (file) res/x.xml ...".
        val variants = dump("dump", "resources", apk).lineSequence()
            .map { it.trim() }
            .dropWhile { !it.startsWith("resource $id ") }
            .drop(1)
            .takeWhile { it.startsWith("(") }
            .toList()
        val file = Regex("""\([^)]*\) \(file\) (\S+) type=XML""")
        val files = variants.mapNotNull { file.matchEntire(it)?.groupValues?.get(1) }
        if (files.isEmpty() || files.size != variants.size) {
            throw GradleException("Cannot read the network security configuration $id: $variants")
        }
        return files
    }

    /**
     * Checks one configuration file. It must forbid plain HTTP by default, and nothing in it may
     * allow it again.
     *
     * @param apk path of the APK.
     * @param path path of the file inside the APK.
     * @throws GradleException if the file could let the app send plain HTTP.
     * @throws org.gradle.process.ProcessExecutionException if `aapt2` fails.
     */
    private fun checkConfiguration(apk: String, path: String) {
        val config = dump("dump", "xmltree", apk, "--file", path)
        val forbidsByDefault = Regex("""base-config[^\n]*\n\s*A: cleartextTrafficPermitted="?false""")
            .containsMatchIn(config)
        // Every value must be the plain word false, not "true" and not a reference to a resource.
        val onlyForbids = Regex("""cleartextTrafficPermitted=(\S+)""")
            .findAll(config)
            .all { it.groupValues[1].trim('"') == "false" }
        if (!forbidsByDefault || !onlyForbids) {
            throw GradleException("The real version must forbid plain HTTP. $path is:\n$config")
        }
    }

    /**
     * Runs `aapt2` and collects what it prints.
     *
     * @param arguments arguments for `aapt2`.
     * @return the standard output of the tool.
     * @throws org.gradle.process.ProcessExecutionException if `aapt2` fails.
     */
    private fun dump(vararg arguments: String): String {
        val output = ByteArrayOutputStream()
        execOperations.exec {
            executable = aapt2.get().asFile.path
            args(*arguments)
            standardOutput = output
        }
        return output.toString(Charsets.UTF_8)
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val checkHttpsOnly = tasks.register<CheckHttpsOnly>("checkHttpsOnly") {
            group = "verification"
            description = "Fails unless the real version allows HTTPS only."
            apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
            aapt2.set(sdkComponents.aapt2.flatMap { it.executable })
        }
        tasks.named("check") { dependsOn(checkHttpsOnly) }
    }
}

// app/gradle.lockfile lists the exact version of every library that the app and its tests run
// with. The build fails if it would use another one, and Trivy reads the file to find libraries
// with known flaws. The Android plugin's own tools, such as lint, are not listed: they are not in
// the app, and their versions change only with the plugin.
dependencyLocking {
    // Strict also fails when the lock file, or a configuration's entry in it, is missing. Android
    // Studio's project sync cannot use it: it resolves copies of the configurations, which are
    // locked too but have no entry under their own names. The default mode still checks every
    // version against the entries that exist. Builds and CI stay strict.
    val studioSync = providers.systemProperty("idea.sync.active").isPresent
    lockMode = if (studioSync) LockMode.DEFAULT else LockMode.STRICT
}

configurations.configureEach {
    if (name.endsWith("RuntimeClasspath")) resolutionStrategy.activateDependencyLocking()
}

// Line coverage of the unit tests. `check` fails below the minimum for every repository
// (decision 0002 in spend-cairn).
kover {
    reports {
        filters {
            excludes {
                // Composables are checked by the UI tests on an emulator (decision 0002).
                annotatedBy("androidx.compose.runtime.Composable")
                // Code that the Compose compiler generates for composables.
                classes("*ComposableSingletons*")
                // Generated by the Android plugin, with no logic.
                classes("*.BuildConfig")
                // Android creates it, so a unit test cannot run it. The UI tests check the screen it
                // shows, but not the activity itself.
                classes("io.github.rj_4.spendcairn.MainActivity*")
                // Screens and a drawing. What these files hold outside the composables only
                // serves them, such as the choice of words, and the UI tests and screenshots check
                // it.
                classes("io.github.rj_4.spendcairn.ui.*ScreenKt*")
                classes("io.github.rj_4.spendcairn.ui.session.PartsKt*")
                classes("io.github.rj_4.spendcairn.ui.session.StonePileKt*")
                classes("io.github.rj_4.spendcairn.ui.expenseform.FormPartsKt*")
                // Composables of Home and of the screens' shared parts. Their lambdas are not left
                // out by the annotation filter, and the UI tests check them.
                classes("io.github.rj_4.spendcairn.ui.home.CategoryPileKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.PeriodBarKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.PeriodSheetKt*")
                classes("io.github.rj_4.spendcairn.ui.analysis.MonthSheetKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.ProfileButtonKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.SearchBoxKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.ExpensesTitleKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.ChoiceSheetKt*")
                classes("io.github.rj_4.spendcairn.ui.expense.FitWidthKt*")
                classes("io.github.rj_4.spendcairn.ui.signedin.BottomBarKt*")
                classes("io.github.rj_4.spendcairn.ui.list.SortButtonKt*")
                // The outline of a category badge, a drawing that no unit test can run.
                classes("io.github.rj_4.spendcairn.ui.expense.Pebble")
                // The sizes of the drawn piles of stones, with no logic.
                classes("io.github.rj_4.spendcairn.ui.session.Pile")
                // A table of colours, with no logic.
                classes("io.github.rj_4.spendcairn.ui.theme.TaxiColors*")
            }
        }
        verify {
            rule {
                minBound(80)
            }
        }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)
    constraints {
        // Without this the app is compiled against Fragment 1.2.5 but runs with 1.5.7, which
        // Google's sign-in libraries bring. Lint sees the old one and fails the build, because
        // versions before 1.3.0 break permission requests. This compiles with what runs.
        implementation(libs.fragment)
    }
    implementation(libs.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    // Named here because the older version that Compose asks for fails on new Android versions.
    androidTestImplementation(libs.espresso.core)
    debugImplementation(libs.compose.ui.test.manifest)
}
