package com.durakai.assistant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic rules and first-pass move advisor for throw-in Durak.
 * This class does not read the screen or perform game actions.
 */
public final class DurakAdvisor {
    private DurakAdvisor() {}

    public enum Suit {
        SPADES("♠"), HEARTS("♥"), DIAMONDS("♦"), CLUBS("♣");
        public final String symbol;
        Suit(String symbol) { this.symbol = symbol; }
    }

    public enum Rank {
        SIX(6, "6"), SEVEN(7, "7"), EIGHT(8, "8"), NINE(9, "9"),
        TEN(10, "10"), JACK(11, "В"), QUEEN(12, "Д"), KING(13, "К"), ACE(14, "Т");
        public final int value;
        public final String label;
        Rank(int value, String label) { this.value = value; this.label = label; }
    }

    public enum Phase { ATTACK, DEFEND, THROW_IN }

    public static final class Card {
        public final Rank rank;
        public final Suit suit;

        public Card(Rank rank, Suit suit) {
            if (rank == null || suit == null) throw new IllegalArgumentException("rank/suit required");
            this.rank = rank;
            this.suit = suit;
        }

        public boolean beats(Card attack, Suit trump) {
            if (attack == null || trump == null) return false;
            if (suit == attack.suit) return rank.value > attack.rank.value;
            return suit == trump && attack.suit != trump;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Card)) return false;
            Card c = (Card) other;
            return rank == c.rank && suit == c.suit;
        }

        @Override public int hashCode() { return rank.value * 31 + suit.ordinal(); }
        @Override public String toString() { return rank.label + suit.symbol; }
    }

    public static final class TablePair {
        public final Card attack;
        public final Card defense; // null while the attack is not covered

        public TablePair(Card attack, Card defense) {
            if (attack == null) throw new IllegalArgumentException("attack card required");
            this.attack = attack;
            this.defense = defense;
        }
    }

    public static final class Recommendation {
        public final Card card; // null means take / no legal card
        public final String action;
        public final String reason;
        public final double opponentBeatProbability;

        private Recommendation(Card card, String action, String reason, double probability) {
            this.card = card;
            this.action = action;
            this.reason = reason;
            this.opponentBeatProbability = probability;
        }

        public String toDisplayString() {
            String p = opponentBeatProbability < 0 ? "" :
                    String.format(java.util.Locale.US, " Вероятность отбиться у соперника: %.0f%%.",
                            opponentBeatProbability * 100.0);
            return action + (card == null ? "" : " " + card) + ". " + reason + p;
        }
    }

    /** Returns the lowest-cost legal move for the requested phase. */
    public static Recommendation recommend(List<Card> hand, List<TablePair> table,
                                           Suit trump, Phase phase) {
        if (hand == null || table == null || trump == null || phase == null)
            throw new IllegalArgumentException("game state is incomplete");

        if (phase == Phase.ATTACK) {
            if (!table.isEmpty()) return noMove("На столе уже есть карты: выбери режим подкидывания.");
            Card best = lowestCost(hand, trump, false);
            return best == null ? noMove("В руке нет карт.") :
                    new Recommendation(best, "Атаковать:", "Начинай с самой дешёвой некозырной карты.", -1);
        }

        if (phase == Phase.THROW_IN) {
            Set<Integer> ranksOnTable = new HashSet<>();
            for (TablePair pair : table) {
                ranksOnTable.add(pair.attack.rank.value);
                if (pair.defense != null) ranksOnTable.add(pair.defense.rank.value);
            }
            Card best = null;
            for (Card c : hand) {
                if (ranksOnTable.contains(c.rank.value) &&
                        (best == null || compareAttackCost(c, best, trump) < 0)) best = c;
            }
            return best == null ? noMove("Нет карты подходящего достоинства для подкидывания.") :
                    new Recommendation(best, "Подкинуть:", "Карта совпадает по достоинству с картой на столе.", -1);
        }

        List<TablePair> uncoveredPairs = new ArrayList<>();
        for (TablePair pair : table) {
            if (pair.defense == null) uncoveredPairs.add(pair);
        }
        if (uncoveredPairs.isEmpty()) return noMove("Все карты на столе уже отбиты.");

        // In Durak the defender may cover any uncovered attack, not only
        // the first one. Compare every legal hand-card/table-pair combination.
        Card best = null;
        Card bestTarget = null;
        for (Card candidate : hand) {
            for (TablePair pair : uncoveredPairs) {
                if (!candidate.beats(pair.attack, trump)) continue;
                if (best == null ||
                        compareDefenseCost(candidate, best, pair.attack, trump) < 0 ||
                        (candidate.equals(best) &&
                         compareDefenseCost(candidate, best, pair.attack, trump) == 0 &&
                         compareAttackCost(pair.attack, bestTarget, trump) < 0)) {
                    best = candidate;
                    bestTarget = pair.attack;
                }
            }
        }
        if (best == null) return new Recommendation(null, "Брать", "Нет карты, которой можно отбиться от любой открытой атаки.", -1);
        return new Recommendation(best, "Отбиться:", "Этой картой можно покрыть " + bestTarget + ". Выбрана минимальная по стоимости защита; козырь сохраняется, если хватает масти.", -1);
    }

    /**
     * Estimates the chance that an opponent holding opponentCards can beat an
     * attack card. seenCards must include all known played/discarded cards;
     * the player's hand is removed automatically. Returns -1 for invalid input.
     */
    public static double estimateOpponentBeatProbability(Card attack, List<Card> hand,
                                                          List<Card> seenCards, Suit trump,
                                                          int opponentCards, int deckSize) {
        if (attack == null || hand == null || seenCards == null || trump == null ||
                (deckSize != 24 && deckSize != 36) || opponentCards < 0) return -1;
        List<Card> full = allCards(deckSize);
        Set<Card> unavailable = new HashSet<>();
        unavailable.addAll(hand);
        unavailable.addAll(seenCards);
        List<Card> unknown = new ArrayList<>();
        for (Card c : full) if (!unavailable.contains(c)) unknown.add(c);
        if (opponentCards > unknown.size() || unknown.isEmpty()) return -1;

        int beaters = 0;
        for (Card c : unknown) if (c.beats(attack, trump)) beaters++;
        if (beaters == 0) return 0.0;
        if (unknown.size() - beaters < opponentCards) return 1.0;

        // Probability of at least one beating card in a random opponent hand.
        double noBeater = 1.0;
        for (int i = 0; i < opponentCards; i++) {
            noBeater *= (double)(unknown.size() - beaters - i) / (unknown.size() - i);
        }
        return Math.max(0.0, Math.min(1.0, 1.0 - noBeater));
    }

    public static List<Card> allCards(int deckSize) {
        if (deckSize != 24 && deckSize != 36)
            throw new IllegalArgumentException("deckSize must be 24 or 36");
        List<Card> cards = new ArrayList<>();
        int firstRank = deckSize == 24 ? 9 : 6;
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) {
                if (rank.value >= firstRank) cards.add(new Card(rank, suit));
            }
        }
        return Collections.unmodifiableList(cards);
    }

    private static Card lowestCost(List<Card> hand, Suit trump, boolean allowTrump) {
        Card best = null;
        for (Card c : hand) {
            if (!allowTrump && c.suit == trump) continue;
            if (best == null || compareAttackCost(c, best, trump) < 0) best = c;
        }
        // If every card is trump, the player must still be able to open with one.
        if (best == null && !allowTrump) {
            for (Card c : hand) {
                if (best == null || c.rank.value < best.rank.value) best = c;
            }
        }
        return best;
    }

    private static int compareAttackCost(Card a, Card b, Suit trump) {
        int at = a.suit == trump ? 1 : 0;
        int bt = b.suit == trump ? 1 : 0;
        if (at != bt) return at - bt;
        if (a.rank.value != b.rank.value) return a.rank.value - b.rank.value;
        return a.suit.ordinal() - b.suit.ordinal();
    }

    private static int compareDefenseCost(Card a, Card b, Card attack, Suit trump) {
        int aTrump = a.suit == trump && attack.suit != trump ? 1 : 0;
        int bTrump = b.suit == trump && attack.suit != trump ? 1 : 0;
        if (aTrump != bTrump) return aTrump - bTrump;
        if (a.suit == b.suit && a.rank.value != b.rank.value)
            return a.rank.value - b.rank.value;
        int aOver = a.rank.value - attack.rank.value;
        int bOver = b.rank.value - attack.rank.value;
        if (aOver != bOver) return aOver - bOver;
        return a.suit.ordinal() - b.suit.ordinal();
    }

    private static Recommendation noMove(String reason) {
        return new Recommendation(null, "Нет хода.", reason, -1);
    }
}
