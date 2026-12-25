package dev.arcast;

/**
 * All of the Gene Keys wording, in one place so it can be swapped. AidaKaze (personal copy) only: the
 * shadow, gift and siddhi names follow Richard Rudd's Gene Keys, whose name is his trademark and whose
 * book is his copyright. A public build would need his permission or descriptions in its own words.
 * Index 1–64 by key (the same number as the Human Design gate); index 0 is unused.
 */
final class GeneKeysText {
    private GeneKeysText() {}

    static final String[] SHADOW = {"",
            "Entropy", "Dislocation", "Chaos", "Intolerance", "Impatience", "Conflict", "Division", "Mediocrity",
            "Inertia", "Self-Obsession", "Obscurity", "Vanity", "Discord", "Compromise", "Dullness", "Indifference",
            "Opinion", "Judgement", "Co-Dependence", "Superficiality", "Control", "Dishonour", "Complexity", "Addiction",
            "Constriction", "Pride", "Selfishness", "Purposelessness", "Half-Heartedness", "Desire", "Arrogance", "Failure",
            "Forgetting", "Force", "Hunger", "Turbulence", "Weakness", "Struggle", "Provocation", "Exhaustion",
            "Fantasy", "Expectation", "Deafness", "Interference", "Dominance", "Seriousness", "Oppression", "Inadequacy",
            "Reaction", "Corruption", "Agitation", "Stress", "Immaturity", "Greed", "Victimisation", "Distraction",
            "Unease", "Dissatisfaction", "Dishonesty", "Limitation", "Psychosis", "Intellect", "Doubt", "Confusion"};

    static final String[] GIFT = {"",
            "Freshness", "Orientation", "Innovation", "Understanding", "Patience", "Diplomacy", "Guidance", "Style",
            "Determination", "Naturalness", "Idealism", "Discrimination", "Discernment", "Competence", "Magnetism",
            "Versatility", "Far-Sightedness", "Integrity", "Sensitivity", "Self-Assurance", "Authority", "Graciousness",
            "Simplicity", "Invention", "Acceptance", "Artfulness", "Altruism", "Totality", "Commitment", "Lightness",
            "Leadership", "Preservation", "Mindfulness", "Strength", "Adventure", "Humanity", "Equality", "Perseverance",
            "Dynamism", "Resolve", "Anticipation", "Detachment", "Insight", "Teamwork", "Synergy", "Delight",
            "Transmutation", "Resourcefulness", "Revolution", "Equilibrium", "Initiative", "Restraint", "Expansion",
            "Aspiration", "Freedom", "Enrichment", "Intuition", "Vitality", "Intimacy", "Realism", "Inspiration",
            "Precision", "Inquiry", "Imagination"};

    static final String[] SIDDHI = {"",
            "Beauty", "Unity", "Innocence", "Forgiveness", "Timelessness", "Peace", "Virtue", "Exquisiteness",
            "Invincibility", "Being", "Light", "Purity", "Empathy", "Bounteousness", "Florescence", "Mastery",
            "Omniscience", "Perfection", "Sacrifice", "Presence", "Valour", "Grace", "Quintessence", "Silence",
            "Universal Love", "Invisibility", "Selflessness", "Immortality", "Devotion", "Rapture", "Humility",
            "Veneration", "Revelation", "Majesty", "Boundlessness", "Compassion", "Tenderness", "Honour", "Liberation",
            "Divine Will", "Emanation", "Celebration", "Epiphany", "Synarchy", "Communion", "Ecstasy",
            "Transfiguration", "Wisdom", "Rebirth", "Harmony", "Awakening", "Stillness", "Superabundance", "Ascension",
            "Freedom", "Intoxication", "Clarity", "Bliss", "Transparency", "Justice", "Sanctity", "Impeccability",
            "Truth", "Illumination"};

    /** The four spheres of the Activation Sequence, in order. */
    static final String[] SPHERES = {"Life's Work", "Evolution", "Radiance", "Purpose"};

    /** Where each sphere comes from, for its card. */
    static final String[] SPHERE_FROM = {"your Personality Sun", "your Personality Earth", "your Design Sun",
            "your Design Earth"};

    /** What each sphere is about, in a line. */
    static final String[] SPHERE_LINE = {
            "How you shine in the world: the work that feels most like you.",
            "Your main challenge to grow through, often met in relationships.",
            "What keeps you well and lights you up: your health and vitality.",
            "Your deepest sense of stability and meaning, grounded in the body."};

    /** What the three levels mean, for the cards. */
    static final String SPECTRUM = "Each key has a shadow (the reactive pattern to notice), a gift (what it becomes "
            + "when you work with it) and a siddhi (its highest expression).";
}
