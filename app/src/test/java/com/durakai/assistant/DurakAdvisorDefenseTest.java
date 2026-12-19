package com.durakai.assistant;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

/** Regression tests for multi-attack defense selection. */
public class DurakAdvisorDefenseTest {
    @Test
    public void mayCoverAnyUncoveredAttackNotOnlyFirst() {
        DurakAdvisor.Card aceHearts = new DurakAdvisor.Card(
                DurakAdvisor.Rank.ACE, DurakAdvisor.Suit.HEARTS);
        DurakAdvisor.Card sixDiamonds = new DurakAdvisor.Card(
                DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.DIAMONDS);
        DurakAdvisor.Card sevenDiamonds = new DurakAdvisor.Card(
                DurakAdvisor.Rank.SEVEN, DurakAdvisor.Suit.DIAMONDS);

        DurakAdvisor.Recommendation result = DurakAdvisor.recommend(
                Arrays.asList(sevenDiamonds),
                Arrays.asList(
                        new DurakAdvisor.TablePair(aceHearts, null),
                        new DurakAdvisor.TablePair(sixDiamonds, null)),
                DurakAdvisor.Suit.CLUBS,
                DurakAdvisor.Phase.DEFEND);

        assertEquals(sevenDiamonds, result.card);
        assertEquals("Отбиться:", result.action);
    }

    @Test
    public void takeOnlyWhenNoUncoveredAttackCanBeCovered() {
        DurakAdvisor.Card aceHearts = new DurakAdvisor.Card(
                DurakAdvisor.Rank.ACE, DurakAdvisor.Suit.HEARTS);
        DurakAdvisor.Card sixDiamonds = new DurakAdvisor.Card(
                DurakAdvisor.Rank.SIX, DurakAdvisor.Suit.DIAMONDS);
        DurakAdvisor.Card sevenClubs = new DurakAdvisor.Card(
                DurakAdvisor.Rank.SEVEN, DurakAdvisor.Suit.SPADES);

        DurakAdvisor.Recommendation result = DurakAdvisor.recommend(
                Arrays.asList(sevenClubs),
                Arrays.asList(
                        new DurakAdvisor.TablePair(aceHearts, null),
                        new DurakAdvisor.TablePair(sixDiamonds, null)),
                DurakAdvisor.Suit.CLUBS,
                DurakAdvisor.Phase.DEFEND);

        assertNull(result.card);
        assertEquals("Брать", result.action);
    }
}
