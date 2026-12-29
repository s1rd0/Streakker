import com.android.ide.common.vectordrawable.Svg2Vector
import java.util.Properties
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.w3c.dom.Element

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localConfig = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use(::load)
}
fun config(env: String, key: String) =
    providers.environmentVariable(env).orNull ?: localConfig.getProperty(key, "")
val endpoint = config("SUPABASE_URL", "supabase.url").trimEnd('/')
val publicKey = config("SUPABASE_PUBLISHABLE_KEY", "supabase.key")
require(endpoint.isEmpty() || endpoint.matches(Regex("https://[a-z0-9]+[.]supabase[.]co")))
require(publicKey.isEmpty() || publicKey.matches(Regex("sb_publishable_[A-Za-z0-9_-]+"))) {
    "Use only the Supabase publishable key. Never package a privileged key in an APK."
}

android {
    namespace = "pl.streakker.app"
    compileSdk = 37

    androidResources {
        generateLocaleConfig = true
        localeFilters += setOf("en", "pl")
    }

    defaultConfig {
        applicationId = "pl.streakker.app"
        minSdk = 26
        targetSdk = 37
        // The channel workflow assigns increasing codes across all three tracks.
        versionCode = providers.gradleProperty("streakkerCode").orNull?.toInt() ?: 23
        versionName = providers.gradleProperty("streakkerVersion").orNull ?: "1.10.0-alpha.1"
        buildConfigField("String", "SUPABASE_URL", "\"$endpoint\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$publicKey\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // The release job signs this APK on a separate runner without checking out the source.
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
        }
        create("local") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
}

// Keep editable SVGs as the only source of badge artwork. The Android Gradle
// plugin also supplies the vector importer used by Android Studio.
abstract class BadgeVectors : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val icons: DirectoryProperty

    @get:OutputDirectory
    abstract val resources: DirectoryProperty

    @TaskAction fun generate() {
        val drawable = resources.dir("drawable").get().asFile
        drawable.mkdirs()
        val files = icons.asFileTree.matching { include("*.svg") }.files.toMutableList()
        files += flightLayers(files.single { it.name == "badge_phoenix.svg" })
        val names = files.map { it.nameWithoutExtension }.toSet()
        drawable.listFiles()?.filter { it.extension == "xml" && it.nameWithoutExtension !in names }
            ?.forEach { it.delete() }
        files.forEach { svg ->
            val xml = drawable.resolve(svg.nameWithoutExtension + ".xml")
            val errors = xml.outputStream().use { Svg2Vector.parseSvgToXml(svg.toPath(), it) }
            check(errors.isNullOrBlank()) { "${svg.name} $errors" }
        }
    }

    // Export the moving parts from the same drawing as the gallery badge.
    // The sun and surrounding embers deliberately stay out of the flying pose.
    private fun flightLayers(svg: File): List<File> {
        val parser = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder()
        val document = parser.parse(svg)
        val root = document.documentElement
        val defs = document.getElementsByTagName("defs").item(0)
        val groups = document.getElementsByTagName("g")
        val transformer = TransformerFactory.newInstance().newTransformer()
        return (0 until groups.length).map { i ->
            val group = groups.item(i) as Element
            val part = group.getAttribute("id")
            require(part.matches(Regex("[a-z_]+")))
            val layer = root.cloneNode(false)
            defs?.let { layer.appendChild(it.cloneNode(true)) }
            layer.appendChild(group.cloneNode(true))
            temporaryDir.resolve("phoenix_$part.svg").also {
                transformer.transform(DOMSource(layer), StreamResult(it))
            }
        }
    }
}

val badgeVectors = tasks.register<BadgeVectors>("badgeVectors") {
    icons.set(layout.projectDirectory.dir("src/main/badges"))
}
androidComponents.onVariants { variant ->
    variant.sources.res?.addGeneratedSourceDirectory(badgeVectors, BadgeVectors::resources)
}

dependencies {
    val compose = platform("androidx.compose:compose-bom:2026.02.01")
    implementation(compose)
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.10.0")
    implementation("androidx.work:work-runtime:2.12.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    androidTestImplementation(compose)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
