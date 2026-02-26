plugins {
    id("simprints.feature")
    id("simprints.library.kotlinSerialization")
}

android {
    namespace = "com.simprints.infra.mathching"
}

dependencies {

    implementation(project(":infra:orchestrator-data"))
    implementation(project(":infra:enrolment-records:repository"))
    implementation(project(":infra:events"))
    implementation(project(":infra:config-store"))
    implementation(project(":infra:license"))

    implementation(project(":face:infra:bio-sdk-resolver"))

    implementation(project(":fingerprint:infra:bio-sdk"))
    implementation(project(":infra:auth-store"))
    implementation(project(":infra:template-protection"))
}
