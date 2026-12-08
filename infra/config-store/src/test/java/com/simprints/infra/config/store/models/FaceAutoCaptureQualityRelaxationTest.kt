package com.simprints.infra.config.store.models

import com.google.common.truth.Truth.*
import com.simprints.core.domain.common.FlowType
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.Mode
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.ParseResult
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.Step
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import org.junit.Test

class FaceAutoCaptureQualityRelaxationTest {
    @Test
    fun `parses the example value of the design`() {
        val json = """
            {"mode": "LOG", "steps": [{"afterMs": 4000, "threshold": 0.45}, {"afterMs": 8000, "threshold": 0.4}], "minFrames": 10}
        """

        assertThat(parse(json)).isEqualTo(
            ParseResult.Valid(
                FaceAutoCaptureQualityRelaxation(
                    mode = Mode.LOG,
                    steps = listOf(Step(4000L, 0.45f), Step(8000L, 0.4f)),
                    minFrames = 10,
                    flows = null,
                ),
            ),
        )
    }

    @Test
    fun `is off when there is no value`() {
        assertThat(FaceAutoCaptureQualityRelaxation.parse(null, 0.5f)).isEqualTo(ParseResult.Off)
        assertThat(FaceAutoCaptureQualityRelaxation.parse(JsonNull, 0.5f)).isEqualTo(ParseResult.Off)
    }

    @Test
    fun `is off in mode OFF, whatever the rest of the value`() {
        assertThat(parse(value(mode = "\"OFF\""))).isEqualTo(ParseResult.Off)
        assertThat(parse(value(mode = "\"off\""))).isEqualTo(ParseResult.Off)
        assertThat(parse("""{"mode": "OFF"}""")).isEqualTo(ParseResult.Off)
        assertThat(parse(value(mode = "\"OFF\"", steps = "[]"))).isEqualTo(ParseResult.Off)
    }

    @Test
    fun `mode is case insensitive`() {
        assertThat(config(value(mode = "\"on\"")).mode).isEqualTo(Mode.ON)
        assertThat(config(value(mode = "\"Log\"")).mode).isEqualTo(Mode.LOG)
    }

    @Test
    fun `only minFrames is coerced`() {
        assertThat(config(value(minFrames = "0")).minFrames).isEqualTo(1)
        assertThat(config(value(minFrames = "-3")).minFrames).isEqualTo(1)
    }

    @Test
    fun `applies to every flow when no flows are listed`() {
        val config = config(value())

        assertThat(config.flows).isNull()
        FlowType.entries.forEach { assertThat(config.appliesTo(it)).isTrue() }
        assertThat(config.appliesTo(null)).isTrue()
    }

    @Test
    fun `applies to the listed flows only`() {
        val config = config(value(flows = """["IDENTIFY", "verify"]"""))

        assertThat(config.flows).containsExactly(FlowType.IDENTIFY, FlowType.VERIFY)
        assertThat(config.appliesTo(FlowType.IDENTIFY)).isTrue()
        assertThat(config.appliesTo(FlowType.VERIFY)).isTrue()
        assertThat(config.appliesTo(FlowType.ENROL)).isFalse()
    }

    @Test
    fun `does not apply to an unknown flow when flows are listed`() {
        val config = config(value(flows = """["ENROL", "IDENTIFY", "VERIFY"]"""))

        assertThat(config.appliesTo(null)).isFalse()
    }

    @Test
    fun `is invalid when the value is not the expected shape`() {
        listOf(
            """"ON"""",
            """["ON"]""",
            """{"mode": "ON", "minFrames": 10}""",
            """{"mode": "ON", "steps": {"afterMs": 4000, "threshold": 0.4}, "minFrames": 10}""",
            """{"mode": "ON", "steps": [4000], "minFrames": 10}""",
            // The value is no longer keyed by SDK and version
            """{"SIM_FACE": {"1.0": {"mode": "ON", "steps": [{"afterMs": 4000, "threshold": 0.4}], "minFrames": 10}}}""",
        ).forEach { json ->
            assertWithMessage(json).that(parse(json)).isInstanceOf(ParseResult.Invalid::class.java)
        }
    }

    @Test
    fun `is invalid when a rule is broken`() {
        mapOf(
            "unknown mode" to value(mode = "\"AUTO\""),
            "missing mode" to """{"steps": [{"afterMs": 4000, "threshold": 0.4}], "minFrames": 10}""",
            "mode is not a string" to value(mode = "1"),
            "empty flows" to value(flows = "[]"),
            "unknown flow" to value(flows = """["IDENTIFY", "CONFIRM"]"""),
            "flow is not a string" to value(flows = """["IDENTIFY", 1]"""),
            "flows is not a list" to value(flows = "\"IDENTIFY\""),
            "empty steps" to value(steps = "[]"),
            "missing minFrames" to """{"mode": "ON", "steps": [{"afterMs": 4000, "threshold": 0.4}]}""",
            "minFrames is not a number" to value(minFrames = "\"ten\""),
            "quoted minFrames" to value(minFrames = "\"10\""),
            "missing afterMs" to value(steps = """[{"threshold": 0.4}]"""),
            "missing threshold" to value(steps = """[{"afterMs": 4000}]"""),
            "afterMs is not a number" to value(steps = """[{"afterMs": "soon", "threshold": 0.4}]"""),
            "threshold is not a number" to value(steps = """[{"afterMs": 4000, "threshold": "low"}]"""),
            "quoted threshold" to value(steps = """[{"afterMs": 4000, "threshold": "0.4"}]"""),
            "afterMs not increasing" to value(steps = """[{"afterMs": 4000, "threshold": 0.45}, {"afterMs": 4000, "threshold": 0.4}]"""),
            "thresholds not decreasing" to value(steps = """[{"afterMs": 4000, "threshold": 0.4}, {"afterMs": 8000, "threshold": 0.4}]"""),
            "threshold equal to the configured one" to value(steps = """[{"afterMs": 4000, "threshold": 0.5}]"""),
            "threshold is not finite" to value(steps = """[{"afterMs": 4000, "threshold": NaN}]"""),
            "threshold above the configured one" to
                value(steps = """[{"afterMs": 4000, "threshold": 0.6}, {"afterMs": 8000, "threshold": 0.4}]"""),
        ).forEach { (rule, json) ->
            assertWithMessage(rule).that(parse(json)).isInstanceOf(ParseResult.Invalid::class.java)
        }
    }

    @Test
    fun `ignores unknown keys`() {
        val json = """{"mode": "ON", "steps": [{"afterMs": 4000, "threshold": 0.4, "note": "x"}], "minFrames": 10, "comment": "pilot"}"""

        assertThat(parse(json)).isInstanceOf(ParseResult.Valid::class.java)
    }

    @Test
    fun `thresholds can be negative when the configured one is`() {
        val json = value(steps = """[{"afterMs": 4000, "threshold": -1.2}]""")

        assertThat(parse(json, qualityThreshold = -1f)).isInstanceOf(ParseResult.Valid::class.java)
        assertThat(parse(json, qualityThreshold = -1.2f)).isInstanceOf(ParseResult.Invalid::class.java)
    }

    private fun value(
        mode: String = "\"ON\"",
        steps: String = """[{"afterMs": 4000, "threshold": 0.4}]""",
        minFrames: String = "10",
        flows: String? = null,
    ) = """{"mode": $mode, "steps": $steps, "minFrames": $minFrames${flows?.let { ", \"flows\": $it" }.orEmpty()}}"""

    private fun parse(
        json: String,
        qualityThreshold: Float = 0.5f,
    ) = FaceAutoCaptureQualityRelaxation.parse(Json.parseToJsonElement(json), qualityThreshold)

    private fun config(json: String) = (parse(json) as ParseResult.Valid).config
}
