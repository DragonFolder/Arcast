package dev.arcast;

/**
 * All of the Destiny Matrix wording (AidaKaze only), in one place so it can be swapped. The 22 major
 * arcana as the Destiny Matrix numbers them (8 Justice, 11 Strength, 22 The Fool), with short meanings and
 * advice written for Arcast. Index 1–22; index 0 is unused.
 */
final class DestinyText {
    private DestinyText() {}

    static final String[] NAME = {"", "The Magician", "The High Priestess", "The Empress", "The Emperor",
            "The Hierophant", "The Lovers", "The Chariot", "Justice", "The Hermit", "Wheel of Fortune", "Strength",
            "The Hanged Man", "Death", "Temperance", "The Devil", "The Tower", "The Star", "The Moon", "The Sun",
            "Judgement", "The World", "The Fool"};

    static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII",
            "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX", "XXI", "XXII"};

    /** A few words under the card's name. */
    static final String[] SHORT = {"",
            "Skill, will, getting started",
            "Intuition, quiet knowing",
            "Growth, comfort, creating",
            "Order, structure, taking charge",
            "Learning, teachers, tradition",
            "Choices, love, partnership",
            "Drive, direction, moving ahead",
            "Fairness, balance, consequences",
            "Solitude, wisdom, looking inward",
            "Luck, cycles, turning points",
            "Courage, patience, inner strength",
            "Pause, surrender, a new angle",
            "Endings, clearing out, change",
            "Balance, healing, moderation",
            "Temptation, attachments, desire",
            "Sudden change, shake-ups, truth",
            "Hope, renewal, inspiration",
            "Uncertainty, dreams, hidden things",
            "Joy, success, warmth",
            "Awakening, a second chance, a call",
            "Completion, wholeness, the wider world",
            "Freedom, play, a leap of faith"};

    /** One line on what the arcana brings, for its card. */
    static final String[] LONG = {"",
            "You have what you need to start: focus your skills on one thing and act.",
            "Answers come from inside more than from others; listen to the quiet voice.",
            "A fertile time for making, nurturing and enjoying the good things around you.",
            "Structure helps: take responsibility, set limits and lead with a steady hand.",
            "Learn from those who know more, or pass on what you've learned yourself.",
            "A choice of the heart: what you pick now says what you value.",
            "Willpower carries you forward; keep your aim steady and your hands on the reins.",
            "What goes around comes around: honest dealings and fair decisions pay off.",
            "Time alone brings clarity; step back from the noise to find your own answer.",
            "Circumstances turn: ride the change rather than fighting it.",
            "Gentle strength wins over force; patience tames what pushes back.",
            "Letting go of control shows you a different view of the same problem.",
            "Something ends so something new can begin; clearing out makes room.",
            "Mix things in the right amounts: slow, steady and in balance.",
            "Notice what holds you too tightly, a habit, a person or a wish.",
            "Old structures crack so the truth can come through; it passes.",
            "After a hard stretch, hope returns: trust the way forward.",
            "Not everything is clear yet; go carefully and trust your instincts.",
            "Warmth and success: share the good mood and be seen.",
            "A wake-up call: look back honestly and answer what calls you now.",
            "A cycle comes round to its end; enjoy what you've built before the next.",
            "A fresh start with open hands: curiosity over certainty."};

    /** The widget's advice for a day with this arcana. */
    static final String[] TIP = {"",
            "Start the thing you've been planning. Use what you already have.",
            "Trust your hunch today. Keep it to yourself for now.",
            "Make something, or treat yourself well. Let things grow.",
            "Put one thing in order today. Be the one who decides.",
            "Ask someone wiser, or teach what you know. Keep to what works.",
            "Choose with your heart today. Say what you want out loud.",
            "Push forward on one goal. Don't let side roads pull you off course.",
            "Keep things fair and finish what you owe. Decide with a clear head.",
            "Take quiet time alone today. Let the answer come slowly.",
            "Go with the change today. Say yes to a lucky break.",
            "Be patient with what pushes back. Stay calm and kind.",
            "Pause before you act. Look at the problem from the other side.",
            "Clear out one thing you've outgrown. Don't start anything big today.",
            "Keep a steady pace today. Don't overdo anything.",
            "Notice what tempts you today. Skip the one thing you know isn't good for you.",
            "Expect a surprise and stay flexible. Don't cling to plans that crack.",
            "Do something hopeful today. Plan the next step you're excited about.",
            "Double-check before you commit today. Trust your gut over rumors.",
            "Enjoy today and share it. Let yourself be seen.",
            "Answer the call you've been putting off. Give something a second chance.",
            "Finish what's open today. Celebrate what you've done.",
            "Try something new just for fun. Leap, but look first."};

    /** The points the widget and alerts watch, with what each is about. */
    static final String[] POINT = {"Personality", "Soul", "Material", "Karmic tail", "Comfort zone", "Year arcana"};
    static final String[] POINT_FROM = {"the day you were born", "the month you were born", "your birth year",
            "the sum of the first three", "the center of your matrix", "the point on your age line for this year"};
    static final String[] POINT_LINE = {
            "How you come across and the talents you show first.",
            "Your inner gifts and what inspires you.",
            "Money, work and the practical side of life.",
            "The old lesson you carry and keep meeting again.",
            "Your core: where you feel most like yourself, and where you can get stuck.",
            "The energy colouring this year of your life."};
}
