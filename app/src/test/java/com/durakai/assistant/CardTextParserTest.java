package com.durakai.assistant;

import org.junit.Test;
import static org.junit.Assert.*;

public class CardTextParserTest {
    @Test public void parsesRankAndSuitTogether() {
        CardTextParser.Result r = CardTextParser.parse("К♠");
        assertTrue(r.isUsable());
        assertEquals(new DurakAdvisor.Card(DurakAdvisor.Rank.KING,
                DurakAdvisor.Suit.SPADES), r.card);
    }

    @Test public void parsesTenAndHeart() {
        CardTextParser.Result r = CardTextParser.parse("10 ♥");
        assertTrue(r.isUsable());
        assertEquals(DurakAdvisor.Rank.TEN, r.card.rank);
        assertEquals(DurakAdvisor.Suit.HEARTS, r.card.suit);
    }

    @Test public void rejectsRankWithoutSuit() {
        CardTextParser.Result r = CardTextParser.parse("Король");
        assertNull(r.card);
        assertFalse(r.isUsable());
    }

    @Test public void rejectsSuitWithoutRank() {
        assertNull(CardTextParser.parse("♣").card);
    }

    @Test public void rejectsNull() {
        assertNull(CardTextParser.parse(null).card);
    }
}
