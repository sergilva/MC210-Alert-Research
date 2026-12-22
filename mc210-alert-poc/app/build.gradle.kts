plugins { id("com.android.application") }
val releaseKeystorePath=System.getenv("MC210_KEYSTORE_PATH")
val releaseStorePassword=System.getenv("MC210_KEYSTORE_PASSWORD")
val releaseKeyAlias=System.getenv("MC210_KEY_ALIAS")
val releaseKeyPassword=System.getenv("MC210_KEY_PASSWORD")
android {
 // 0.11.12: confirm exported MP4 completion only after a positive stable MediaStore size.
 namespace="org.mc210alert.poc"
 compileSdk=35
 defaultConfig {
  applicationId="org.mc210alert.poc"
  minSdk=26
  targetSdk=35
  versionCode=23
  versionName="0.11.12"
 }
 compileOptions {
  sourceCompatibility=JavaVersion.VERSION_17
  targetCompatibility=JavaVersion.VERSION_17
 }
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
