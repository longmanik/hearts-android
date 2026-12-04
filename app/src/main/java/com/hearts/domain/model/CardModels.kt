package com.hearts.domain.model

enum class Suit(val code: Char, val symbol: String) {
    CLUBS('C', "♣"),
    DIAMONDS('D', "♦"),
    SPADES('S', "♠"),
    HEARTS('H', "♥")
}

enum class Rank(val value: Int, val label: String) {
    TWO(2, "2"), THREE(3, "3"), FOUR(4, "4"), FIVE(5, "5"),
    SIX(6, "6"), SEVEN(7, "7"), EIGHT(8, "8"), NINE(9, "9"),
    TEN(10, "10"), JACK(11, "J"), QUEEN(12, "Q"), KING(13, "K"), ACE(14, "A")
}

data class Card(val rank: Rank, val suit: Suit) : Comparable<Card> {
    val points: Int
        get() = when {
            suit == Suit.SPADES && rank == Rank.QUEEN -> 13
            suit == Suit.HEARTS -> 1
            else -> 0
        }

    val isQueenOfSpades: Boolean
        get() = suit == Suit.SPADES && rank == Rank.QUEEN

    val isTwoOfClubs: Boolean
        get() = suit == Suit.CLUBS && rank == Rank.TWO

    override fun compareTo(other: Card): Int =
        compareValuesBy(this, other, { it.suit.ordinal }, { it.rank.value })

    override fun toString(): String = "${rank.label}${suit.code}"

    companion object {
        fun fullDeck(): List<Card> =
            Suit.entries.flatMap { suit -> Rank.entries.map { rank -> Card(rank, suit) } }
    }
}

enum class Seat {
    NORTH, EAST, SOUTH, WEST;

    fun nextClockwise(): Seat = entries[(ordinal + 1) % entries.size]

    fun passTarget(direction: PassDirection): Seat? = when (direction) {
        PassDirection.LEFT -> nextClockwise()
        PassDirection.RIGHT -> nextClockwise().nextClockwise().nextClockwise()
        PassDirection.ACROSS -> nextClockwise().nextClockwise()
        PassDirection.HOLD -> null
    }
}

enum class PassDirection {
    LEFT, RIGHT, ACROSS, HOLD;

    companion object {
        fun forRound(roundNumber: Int): PassDirection =
            entries[(roundNumber - 1) % entries.size]
    }
}

data class PlayedCard(val seat: Seat, val card: Card)
