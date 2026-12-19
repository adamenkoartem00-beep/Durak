package com.durakai.assistant;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class DurakAdvisorTest {
    private DurakAdvisor.Card c(DurakAdvisor.Rank rank, DurakAdvisor.Suit suit) {
        return new DurakAdvisor.Card(rank, suit);
    }

    @Test public void attackChoosesLowNonTrump() {
        List<DurakAdvisor.Card> hand = Arrays.asList(
                c(DurakAdvisor.Rank.SEVEN, DurakAdvisor.Suit.CLUBS),
                c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.DIAMONDS),
                c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.SPADES));
        DurakAdvisor.Recommendation r = DurakAdvisor.recommend(
                hand, new ArrayList<DurakAdvisor.TablePair>(),
                DurakAdvisor.Suit.SPADES, DurakAdvisor.Phase.ATTACK);
        assertEquals(c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.DIAMONDS), r.card);
    }

    @Test public void defenseKeepsTrumpWhenSameSuitWorks() {
        DurakAdvisor.Card attack = c(DurakAdvisor.Rank.NINE, DurakAdvisor.Suit.DIAMONDS);
        List<DurakAdvisor.Card> hand = Arrays.asList(
                c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.SPADES),
                c(DurakAdvisor.Rank.TEN, DurakAdvisor.Suit.DIAMONDS));
        DurakAdvisor.Recommendation r = DurakAdvisor.recommend(hand,
                Arrays.asList(new DurakAdvisor.TablePair(attack, null)),
                DurakAdvisor.Suit.SPADES, DurakAdvisor.Phase.DEFEND);
        assertEquals(c(DurakAdvisor.Rank.TEN, DurakAdvisor.Suit.DIAMONDS), r.card);
    }

    @Test public void throwInMustMatchRankOnTable() {
        List<DurakAdvisor.Card> hand = Arrays.asList(
                c(DurakAdvisor.Rank.NINE, DurakAdvisor.Suit.SPADES),
                c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.HEARTS));
        List<DurakAdvisor.TablePair> table = Arrays.asList(new DurakAdvisor.TablePair(
                c(DurakAdvisor.Rank.SEVEN, DurakAdvisor.Suit.DIAMONDS),
                c(DurakAdvisor.Rank.NINE, DurakAdvisor.Suit.CLUBS)));
        DurakAdvisor.Recommendation r = DurakAdvisor.recommend(hand, table,
                DurakAdvisor.Suit.SPADES, DurakAdvisor.Phase.THROW_IN);
        assertEquals(c(DurakAdvisor.Rank.NINE, DurakAdvisor.Suit.SPADES), r.card);
    }

    @Test public void noDefenseMeansTake() {
        DurakAdvisor.Recommendation r = DurakAdvisor.recommend(
                Arrays.asList(c(DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.HEARTS)),
                Arrays.asList(new DurakAdvisor.TablePair(
                        c(DurakAdvisor.Rank.ACE, DurakAdvisor.Suit.HEARTS), null)),
                DurakAdvisor.Suit.SPADES, DurakAdvisor.Phase.DEFEND);
        assertNull(r.card);
        assertEquals("Брать", r.action);
    }

    @Test public void supportsBothDeckSizes() {
        assertEquals(24, DurakAdvisor.allCards(24).size());
        assertEquals(36, DurakAdvisor.allCards(36).size());
    }

    @Test public void probabilityIsCertainWhenOnlyBeaterIsUnknown() {
        DurakAdvisor.Card attack = c(DurakAdvisor.Rank.NINE, DurakAdvisor.Suit.HEARTS);
        DurakAdvisor.Card beater = c(DurakAdvisor.Rank.TEN, DurakAdvisor.Suit.HEARTS);
        List<DurakAdvisor.Card> hand = new ArrayList<>(DurakAdvisor.allCards(24));
        hand.remove(attack);
        hand.remove(beater);
        double p = DurakAdvisor.estimateOpponentBeatProbability(attack, hand,
                Arrays.asList(attack), DurakAdvisor.Suit.SPADES, 1, 24);
        assertEquals(1.0, p, 0.000001);
    }
}
