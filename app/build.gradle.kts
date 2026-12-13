plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ru.makson.schoolwidget"
    compileSdk = 35

    defaultConfig {
        applicationId = "ru.makson.schoolwidget"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.1.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-defaults.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

// На Windows с кириллическим путём проекта Gradle-воркер не всегда может
// загрузить классы тестов по исходному пути. Кладём скомпилированные тесты
// в ASCII-директорию и подменяем classpath только для тасков тестов.
// На других ОС / ASCII-путях этот обход не применяется.
if (System.getProperty("os.name").startsWith("Windows") &&
    rootDir.absolutePath.any { it.code > 127 }
) {
    tasks.withType<Test>().configureEach {
        val asciiDir = file(System.getProperty("java.io.tmpdir") + "/schoolwidget-test-classes")
        doFirst {
            // Все записи classpath с не-ASCII путём копируем под ASCII-путь.
            val nonAscii = classpath.files.filter { entry ->
                entry.absolutePath.any { it.code > 127 }
            }.toSet()
            if (nonAscii.isEmpty()) return@doFirst
            // Убираем классы от предыдущих прогонов, иначе они затеняют свежие.
            asciiDir.deleteRecursively()
            asciiDir.mkdirs()
            val copied = nonAscii.map { entry ->
                val target = File(asciiDir, "cp_" + entry.name)
                if (entry.isDirectory) entry.copyRecursively(target, overwrite = true)
                else if (entry.exists()) entry.copyTo(target, overwrite = true)
                target
            }
            val asciiTestDirs = testClassesDirs.files.filter { it in nonAscii }.map { entry ->
                File(asciiDir, "cp_" + entry.name)
            }
            testClassesDirs = files(asciiTestDirs + listOf(asciiDir))
            classpath = files(
                listOf(asciiDir) + copied + classpath.files.filterNot { nonAscii.contains(it) }
            )
        }
    }
}
