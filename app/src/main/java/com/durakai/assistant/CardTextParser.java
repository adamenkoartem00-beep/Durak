package com.durakai.assistant;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conservative parser for card tokens returned by OCR.
 * It only accepts a rank and an explicit suit glyph in the same token.
 * It is not a visual card detector; ambiguous OCR is rejected.
 */
public final class CardTextParser {
    private static final Pattern TOKEN = Pattern.compile(
            "(?iu)(10|[6-9]|[ВBДQКKТA])\\s*([♠♤♥♡♦♢♣♧])");
    private CardTextParser() {}

    public static final class Result {
        public final DurakAdvisor.Card card;
        public final double confidence;
        public final String source;
        Result(DurakAdvisor.Card card, double confidence, String source) {
            this.card = card;
            this.confidence = confidence;
            this.source = source;
        }
        public boolean isUsable() { return card != null && confidence >= 0.90; }
    }

    public static Result parse(String text) {
        if (text == null) return new Result(null, 0.0, "");
        Matcher m = TOKEN.matcher(text.toUpperCase(Locale.ROOT));
        if (!m.find()) return new Result(null, 0.0, text);
        DurakAdvisor.Rank rank = rank(m.group(1));
        DurakAdvisor.Suit suit = suit(m.group(2));
        if (rank == null || suit == null) return new Result(null, 0.0, text);
        // OCR output alone is not sufficient evidence for automatic play advice.
        return new Result(new DurakAdvisor.Card(rank, suit), 0.90, m.group());
    }

    private static DurakAdvisor.Rank rank(String value) {
        switch (value.toUpperCase(Locale.ROOT)) {
            case "6": return DurakAdvisor.Rank.SIX;
            case "7": return DurakAdvisor.Rank.SEVEN;
            case "8": return DurakAdvisor.Rank.EIGHT;
            case "9": return DurakAdvisor.Rank.NINE;
            case "10": return DurakAdvisor.Rank.TEN;
            case "В": case "B": return DurakAdvisor.Rank.JACK;
            case "Д": case "Q": return DurakAdvisor.Rank.QUEEN;
            case "К": case "K": return DurakAdvisor.Rank.KING;
            case "Т": case "A": return DurakAdvisor.Rank.ACE;
            default: return null;
        }
    }

    private static DurakAdvisor.Suit suit(String value) {
        switch (value) {
            case "♠": case "♤": return DurakAdvisor.Suit.SPADES;
            case "♥": case "♡": return DurakAdvisor.Suit.HEARTS;
            case "♦": case "♢": return DurakAdvisor.Suit.DIAMONDS;
            case "♣": case "♧": return DurakAdvisor.Suit.CLUBS;
            default: return null;
        }
    }
}
