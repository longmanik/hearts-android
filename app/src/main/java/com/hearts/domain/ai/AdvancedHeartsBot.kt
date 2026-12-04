package com.hearts.domain.ai

import com.hearts.domain.engine.RulesEngine
import com.hearts.domain.model.*

class AdvancedHeartsBot(val seat: Seat) {

    private val hand = mutableListOf<Card>()
    private val playedCards = mutableSetOf<Card>()
    private val voidSuits = Seat.entries.associateWith { mutableSetOf<Suit>() }

    private var passedToSeat: Seat? = null
    private val cardsGiven = mutableSetOf<Card>()
    private var passedFromSeat: Seat? = null
    private val cardsReceived = mutableSetOf<Card>()

    var shootingMoon: Boolean = false
        private set
    var coalitionTarget: Seat? = null
        private set
    private var heartsBroken: Boolean = false

    fun setHand(cards: List<Card>) {
        hand.clear()
        hand.addAll(cards.sorted())
        resetRoundMemory()
    }

    fun resetRoundMemory() {
        playedCards.clear()
        voidSuits.values.forEach { it.clear() }
        passedToSeat = null
        cardsGiven.clear()
        passedFromSeat = null
        cardsReceived.clear()
        shootingMoon = false
        coalitionTarget = null
        heartsBroken = false
    }

    fun countSolidWinners(suit: Suit): Int {
        val ranks = hand.filter { it.suit == suit }
            .map { it.rank.value }
            .sortedDescending()
        if (ranks.isEmpty()) return 0

        var winners = 0
        var expected = Rank.ACE.value
        for (r in ranks) {
            if (r == expected) {
                winners++
                expected--
            } else {
                break
            }
        }
        if (winners >= 3 && ranks.size >= 5) {
            winners = ranks.size
        }
        return winners
    }

    fun isQsTrulySafe(): Boolean {
        val spades = hand.filter { it.suit == Suit.SPADES }
        val qs = Card(Rank.QUEEN, Suit.SPADES)
        if (qs !in spades) return true

        val hasCrown = listOf(Rank.ACE, Rank.KING, Rank.QUEEN)
            .all { r -> spades.any { it.rank == r } }
        if (hasCrown) return true

        val hasQuickVoid = listOf(Suit.DIAMONDS, Suit.CLUBS)
            .any { s -> hand.count { it.suit == s } <= 1 }
        return spades.size >= 5 && hasQuickVoid
    }

    fun evaluateCoalition(scores: Map<Seat, Int>) {
        coalitionTarget = scores
            .filter { (s, pts) -> s != seat && pts >= 75 }
            .maxByOrNull { it.value }
            ?.key
    }

    fun evaluatePostPassStrategy() {
        val spades = hand.filter { it.suit == Suit.SPADES }
        val hearts = hand.filter { it.suit == Suit.HEARTS }

        val hasSpadeCrown = listOf(Rank.ACE, Rank.KING, Rank.QUEEN)
            .all { r -> spades.any { it.rank == r } }
        val hasSpadeCtrl = hasSpadeCrown || (spades.any { it.rank == Rank.QUEEN } && spades.size >= 4)

        val totalWinners = Suit.entries.sumOf { countSolidWinners(it) }
        val hasLongCrown = listOf(Suit.HEARTS, Suit.DIAMONDS, Suit.CLUBS).any { s ->
            countSolidWinners(s) >= 4 && hand.count { it.suit == s } >= 5
        }

        shootingMoon = if (coalitionTarget != null) {
            false
        } else {
            hasSpadeCtrl && (hasLongCrown || (hearts.size >= 5 && totalWinners >= 7))
        }
    }

    fun choose3CardsToPass(targetSeat: Seat): List<Card> {
        val spades = hand.filter { it.suit == Suit.SPADES }
        val hasSpadeCrown = listOf(Rank.ACE, Rank.KING, Rank.QUEEN)
            .all { r -> spades.any { it.rank == r } }
        val hasSideLong = listOf(Suit.DIAMONDS, Suit.CLUBS)
            .any { s -> countSolidWinners(s) >= 4 && hand.count { it.suit == s } >= 5 }
        val hasHeartLong = countSolidWinners(Suit.HEARTS) >= 4 && hand.count { it.suit == Suit.HEARTS } >= 5

        val candidates = mutableListOf<Card>()

        if (coalitionTarget != null && targetSeat == coalitionTarget) {
            val priority = listOf(
                Card(Rank.QUEEN, Suit.SPADES), Card(Rank.ACE, Suit.SPADES), Card(Rank.KING, Suit.SPADES),
                Card(Rank.ACE, Suit.HEARTS), Card(Rank.KING, Suit.HEARTS), Card(Rank.QUEEN, Suit.HEARTS)
            )
            for (p in priority) {
                if (p in hand && candidates.size < 3) candidates.add(p)
            }
        } else if (hasSpadeCrown && hasSideLong) {
            val hearts = hand.filter { it.suit == Suit.HEARTS }.sortedBy { it.rank.value }
            if (countSolidWinners(Suit.HEARTS) < 3 && hearts.size <= 3) {
                candidates.addAll(hearts)
            }
        } else if (hasSpadeCrown && hasHeartLong) {
            val losers = hand
                .filter { it.suit in listOf(Suit.CLUBS, Suit.DIAMONDS) && countSolidWinners(it.suit) < 3 }
                .sortedBy { it.rank.value }
            candidates.addAll(losers.take(3))
        }

        if (candidates.size < 3) {
            val qs = Card(Rank.QUEEN, Suit.SPADES)
            if (qs in hand && !isQsTrulySafe() && qs !in candidates) {
                candidates.add(qs)
            }
            for (suit in listOf(Suit.CLUBS, Suit.DIAMONDS)) {
                val suitCards = hand.filter { it.suit == suit && it !in candidates }
                val hasTopHonors = suitCards.any { it.rank.value >= Rank.KING.value }
                if (suitCards.size in 1..2 && !hasTopHonors && candidates.size + suitCards.size <= 3) {
                    candidates.addAll(suitCards)
                }
            }
        }

        if (candidates.size < 3) {
            val remaining = hand.filter { it !in candidates }
                .sortedWith(
                    compareByDescending<Card> { if (it.suit in listOf(Suit.SPADES, Suit.HEARTS)) 1 else 0 }
                        .thenByDescending { it.rank.value }
                )
            candidates.addAll(remaining.take(3 - candidates.size))
        }

        val passed = candidates.take(3)
        passedToSeat = targetSeat
        cardsGiven.clear()
        cardsGiven.addAll(passed)
        hand.removeAll(passed)
        return passed
    }

    fun receivePassedCards(fromSeat: Seat, cards: List<Card>) {
        passedFromSeat = fromSeat
        cardsReceived.clear()
        cardsReceived.addAll(cards)
        hand.addAll(cards)
        hand.sort()
        evaluatePostPassStrategy()
    }

    fun observeTrick(trick: List<PlayedCard>) {
        if (trick.isEmpty()) return
        val leadSuit = trick.first().card.suit
        for ((playerSeat, card) in trick) {
            playedCards.add(card)
            if (card.suit == Suit.HEARTS) {
                heartsBroken = true
            }
            if (card.suit != leadSuit) {
                voidSuits[playerSeat]?.add(leadSuit)
            }
            cardsGiven.remove(card)
        }
    }

    private fun getPlayersAfterMe(leadSeat: Seat): List<Seat> {
        val order = generateSequence(leadSeat) { it.nextClockwise() }.take(4).toList()
        return order.drop(order.indexOf(seat) + 1)
    }

    fun findFinesseCard(suit: Suit, currentTrick: List<PlayedCard>, leadSeat: Seat): Card? {
        val myCards = hand.filter { it.suit == suit }.sortedBy { it.rank.value }
        if (myCards.size < 2) return null

        val playersAfter = getPlayersAfterMe(leadSeat)
        val highestOnTable = currentTrick
            .filter { it.card.suit == suit }
            .maxOfOrNull { it.card.rank.value } ?: 0

        for (i in 0 until myCards.size - 1) {
            val candidate = myCards[i]
            val candVal = candidate.rank.value

            val missingHigher = Rank.entries
                .filter { it.value > candVal }
                .map { Card(it, suit) }
                .filter { it !in playedCards && it !in hand }

            if (missingHigher.isEmpty()) continue

            val certainFinesse = missingHigher.all { card ->
                card in cardsGiven && passedToSeat != null && passedToSeat !in playersAfter
            }

            val probFinesse = missingHigher.size == 1 && playersAfter.size == 1

            if ((certainFinesse || probFinesse) && candVal > highestOnTable) {
                return candidate
            }
        }
        return null
    }

    fun chooseCardToPlay(currentTrick: List<PlayedCard>, isFirstTrick: Boolean): Card {
        val legal = RulesEngine.getLegalMoves(hand, currentTrick, heartsBroken, isFirstTrick)
        if (legal.size == 1) return legal.first().also { hand.remove(it) }

        val chosen = if (shootingMoon) {
            chooseMoonCard(legal, currentTrick)
        } else {
            chooseDefensiveCard(legal, currentTrick)
        }

        hand.remove(chosen)
        return chosen
    }

    private fun chooseMoonCard(legal: List<Card>, currentTrick: List<PlayedCard>): Card {
        return if (currentTrick.isEmpty()) {
            legal.maxBy { it.rank.value }
        } else {
            val leadSuit = currentTrick.first().card.suit
            val inSuit = legal.filter { it.suit == leadSuit }
            if (inSuit.isNotEmpty()) {
                inSuit.maxBy { it.rank.value }
            } else {
                legal.minWith(compareBy<Card> { it.points }.thenBy { it.rank.value })
            }
        }
    }

    private fun chooseDefensiveCard(legal: List<Card>, currentTrick: List<PlayedCard>): Card {
        if (currentTrick.isEmpty()) {
            val qs = Card(Rank.QUEEN, Suit.SPADES)
            if (qs !in hand && qs !in playedCards) {
                val safeSpadeLead = legal
                    .filter { it.suit == Suit.SPADES && it.rank.value < Rank.QUEEN.value }
                    .maxByOrNull { it.rank.value }
                if (safeSpadeLead != null) return safeSpadeLead
            }
            return legal.minWith(compareBy<Card> { it.points }.thenBy { it.rank.value })
        }

        val leadSuit = currentTrick.first().card.suit
        val leadSeat = currentTrick.first().seat
        val playersAfter = getPlayersAfterMe(leadSeat)
        val highestOnTable = currentTrick
            .filter { it.card.suit == leadSuit }
            .maxOf { it.card.rank.value }
        val trickHasPoints = currentTrick.any { it.card.points > 0 }

        val inSuit = legal.filter { it.suit == leadSuit }

        if (inSuit.isNotEmpty()) {
            if (!trickHasPoints) {
                findFinesseCard(leadSuit, currentTrick, leadSeat)?.let { return it }
            }

            if (playersAfter.isEmpty() && !trickHasPoints) {
                val safeWinners = inSuit.filter { !it.isQueenOfSpades }
                if (safeWinners.isNotEmpty()) return safeWinners.maxBy { it.rank.value }
            }

            val underCards = inSuit.filter { it.rank.value < highestOnTable }
            if (underCards.isNotEmpty()) {
                return underCards.maxBy { it.rank.value }
            }

            val nonQs = inSuit.filter { !it.isQueenOfSpades }
            return if (nonQs.isNotEmpty()) nonQs.minBy { it.rank.value } else inSuit.first()
        }

        val qs = legal.find { it.isQueenOfSpades }
        if (qs != null) return qs

        val highHearts = legal.filter { it.suit == Suit.HEARTS }.maxByOrNull { it.rank.value }
        if (highHearts != null) return highHearts

        val dangerousSpades = legal
            .filter { it.suit == Suit.SPADES && it.rank.value >= Rank.KING.value }
            .maxByOrNull { it.rank.value }
        if (dangerousSpades != null) return dangerousSpades

        return legal.maxWith(
            compareBy<Card> { it.rank.value }
                .thenByDescending { c -> hand.count { it.suit == c.suit } }
        )
    }
}
