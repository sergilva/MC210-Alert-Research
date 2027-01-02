plugins { id("com.android.application") }
val releaseKeystorePath=System.getenv("MC210_KEYSTORE_PATH")
val releaseStorePassword=System.getenv("MC210_KEYSTORE_PASSWORD")
val releaseKeyAlias=System.getenv("MC210_KEY_ALIAS")
val releaseKeyPassword=System.getenv("MC210_KEY_PASSWORD")
android {
 // 0.11.15: add a bounded per-device RECORD_DOWNLOAD readiness gate.
 namespace="org.mc210alert.poc"
 compileSdk=35
 defaultConfig {
  applicationId="org.mc210alert.poc"
  minSdk=26
  targetSdk=35
  versionCode=26
  versionName="0.11.15"
 }
 compileOptions {
  sourceCompatibility=JavaVersion.VERSION_17
  targetCompatibility=JavaVersion.VERSION_17
 }
 testOptions { unitTests.isReturnDefaultValues = true }
 signingConfigs {
  create("release") {
   if(!releaseKeystorePath.isNullOrBlank()){
    storeFile=file(releaseKeystorePath)
    storePassword=releaseStorePassword
    keyAlias=releaseKeyAlias
    keyPassword=releaseKeyPassword
   }
  }
 }
 buildTypes {
  getByName("release"){
   isMinifyEnabled=false
   if(!releaseKeystorePath.isNullOrBlank()) signingConfig=signingConfigs.getByName("release")
  }
 }
}
dependencies {
 testImplementation("junit:junit:4.13.2")
}
