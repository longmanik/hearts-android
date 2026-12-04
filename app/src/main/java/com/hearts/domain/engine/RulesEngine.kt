package com.hearts.domain.engine

import com.hearts.domain.model.*

object RulesEngine {
    const val TOTAL_ROUND_POINTS = 26

    fun isRoundOverEarly(playedCards: Set<Card>): Boolean =
        playedCards.sumOf { it.points } >= TOTAL_ROUND_POINTS

    fun getLegalMoves(
        hand: List<Card>,
        currentTrick: List<PlayedCard>,
        heartsBroken: Boolean,
        isFirstTrick: Boolean
    ): List<Card> {
        if (hand.isEmpty()) return emptyList()

        if (isFirstTrick && currentTrick.isEmpty()) {
            hand.find { it.isTwoOfClubs }?.let { return listOf(it) }
        }

        if (currentTrick.isEmpty()) {
            if (heartsBroken) return hand
            val nonHearts = hand.filter { it.suit != Suit.HEARTS }
            return nonHearts.ifEmpty { hand }
        }

        val leadSuit = currentTrick.first().card.suit
        val matchingSuit = hand.filter { it.suit == leadSuit }
        if (matchingSuit.isNotEmpty()) {
            return matchingSuit
        }

        if (isFirstTrick) {
            val nonPenalty = hand.filter { it.points == 0 }
            if (nonPenalty.isNotEmpty()) return nonPenalty
        }

        return hand
    }

    fun determineTrickWinner(trick: List<PlayedCard>): Seat {
        require(trick.size == 4) { "Lewa musi mieć 4 karty" }
        val leadSuit = trick.first().card.suit
        return trick
            .filter { it.card.suit == leadSuit }
            .maxBy { it.card.rank.value }
            .seat
    }

    fun calculateRoundScores(tricksTaken: Map<Seat, List<Card>>): Map<Seat, Int> {
        val rawPoints = Seat.entries.associateWith { seat ->
            tricksTaken[seat].orEmpty().sumOf { it.points }
        }

        val moonShooter = rawPoints.entries.find { it.value == TOTAL_ROUND_POINTS }?.key
        return if (moonShooter != null) {
            Seat.entries.associateWith { seat -> if (seat == moonShooter) 0 else TOTAL_ROUND_POINTS }
        } else {
            rawPoints
        }
    }
}
