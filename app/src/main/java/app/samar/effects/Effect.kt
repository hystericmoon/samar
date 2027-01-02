package app.samar.effects

/** The six privacy effects: four blur/obscure shaders, solid fill, and Haho solid cut-paper shapes. */
enum class Effect(val label: String, val available: Boolean) {
    Gaussian("Blur", available = true),
    Glass("Glass", available = true),
    Smear("Smear", available = true),
    Pixelate("Pixel", available = true),
    Solid("Solid", available = true),
    Shapes("Shapes", available = true);

    /** Solid and Shapes are always full opaque covers, so the intensity slider does not apply. */
    val usesIntensity get() = this != Solid && this != Shapes
}

/** Haho's six flat geometric paper shapes — all 100% solid opaque fills for zero face leakage. */
enum class PaperShape(val label: String) {
    Circle("Circle"),
    Block("Block"),
    Arch("Arch"),
    Quarter("Quarter"),
    Half("Half"),
    Triangle("Triangle"),
}
