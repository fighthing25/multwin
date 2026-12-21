plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace="id.multwin.app"; compileSdk=34
 defaultConfig { applicationId="id.multwin.app"; minSdk=26; targetSdk=34; versionCode=10; versionName="1.0.0" }
 buildTypes { release { isMinifyEnabled=true; isShrinkResources=true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),"proguard-rules.pro") } }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" } }
dependencies { implementation("androidx.webkit:webkit:1.12.1") }
