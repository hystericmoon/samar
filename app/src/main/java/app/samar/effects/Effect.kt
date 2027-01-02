package app.samar.effects

/** The five privacy effects: four blur/obscure shaders and a solid fill. */
enum class Effect(val label: String, val available: Boolean) {
    Gaussian("Blur", available = true),
    Glass("Glass", available = true),
    Smear("Smear", available = true),
    Pixelate("Pixel", available = true),
    Solid("Solid", available = true);

    /** Solid is always a full opaque cover, so the intensity slider does not apply. */
    val usesIntensity get() = this != Solid
}
