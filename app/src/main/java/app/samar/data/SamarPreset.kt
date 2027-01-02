package app.samar.data

import app.samar.effects.Effect
import app.samar.effects.EffectRenderer

/** One-tap editing presets surfaced on Home and ready for Quick Share. */
data class SamarPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val effect: Effect,
    val intensity: Float,
    val solidColor: Int = EffectRenderer.SOLID_FILL,
)

object SamarPresets {
    val all = listOf(
        SamarPreset("default", "Default", "Blur", Effect.Gaussian, 0.70f),
        SamarPreset("story", "Story", "Smear", Effect.Smear, 0.75f),
        SamarPreset("public", "Public", "Solid", Effect.Solid, 1.0f, solidColor = 0xFF170C3B.toInt()),
    )
    val default = all.first()
}
