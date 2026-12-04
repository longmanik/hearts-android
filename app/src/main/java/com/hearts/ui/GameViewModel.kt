package com.hearts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearts.domain.ai.AdvancedHeartsBot
import com.hearts.domain.engine.RulesEngine
import com.hearts.domain.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GamePhase {
    PASSING,
    PLAYING,
    ROUND_END,
    MATCH_END
}

data class GameUiState(
    val roundNumber: Int = 1,
    val phase: GamePhase = GamePhase.PASSING,
    val passDirection: PassDirection = PassDirection.LEFT,
    val playerHand: List<Card> = emptyList(),
    val selectedPassCards: Set<Card> = emptySet(),
    val currentTrick: List<PlayedCard> = emptyList(),
    val lastTrick: List<PlayedCard> = emptyList(),
    val lastTrickWinner: Seat? = null,
    val turnSeat: Seat = Seat.SOUTH,
    val heartsBroken: Boolean = false,
    val roundPoints: Map<Seat, Int> = Seat.entries.associateWith { 0 },
    val totalScores: Map<Seat, Int> = Seat.entries.associateWith { 0 },
    val statusMessage: String = "",
    val isBusy: Boolean = false
)

class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val bots: Map<Seat, AdvancedHeartsBot> = mapOf(
        Seat.NORTH to AdvancedHeartsBot(Seat.NORTH),
        Seat.EAST to AdvancedHeartsBot(Seat.EAST),
        Seat.WEST to AdvancedHeartsBot(Seat.WEST)
    )

    private var playerHandInternal = mutableListOf<Card>()
    private val tricksTaken = Seat.entries.associateWith { mutableListOf<Card>() }.toMutableMap()
    private val playedCardsInRound = mutableSetOf<Card>()
    private var trickNumber = 1
    private var turnLoopJob: Job? = null

    init {
        startNewMatch()
    }

    fun startNewMatch() {
        turnLoopJob?.cancel()
        _uiState.value = GameUiState(totalScores = Seat.entries.associateWith { 0 })
        startRound(roundNumber = 1, existingTotals = Seat.entries.associateWith { 0 })
    }

    fun startNextRound() {
        val current = _uiState.value
        if (current.phase == GamePhase.MATCH_END) {
            startNewMatch()
            return
        }
        startRound(roundNumber = current.roundNumber + 1, existingTotals = current.totalScores)
    }

    private fun startRound(roundNumber: Int, existingTotals: Map<Seat, Int>) {
        turnLoopJob?.cancel()
        val direction = PassDirection.forRound(roundNumber)
        val deck = Card.fullDeck().shuffled()

        tricksTaken.values.forEach { it.clear() }
        playedCardsInRound.clear()
        trickNumber = 1

        val handsBySeat = Seat.entries.mapIndexed { idx, seat ->
            seat to deck.subList(idx * 13, (idx + 1) * 13).sorted()
        }.toMap()

        playerHandInternal = handsBySeat[Seat.SOUTH].orEmpty().toMutableList()
        bots.forEach { (seat, bot) ->
            bot.setHand(handsBySeat[seat].orEmpty())
            bot.evaluateCoalition(existingTotals)
        }

        val initialPhase = if (direction == PassDirection.HOLD) GamePhase.PLAYING else GamePhase.PASSING
        val startSeat = if (initialPhase == GamePhase.PLAYING) {
            findTwoOfClubsOwner(handsBySeat)
        } else {
            Seat.SOUTH
        }

        _uiState.value = GameUiState(
            roundNumber = roundNumber,
            phase = initialPhase,
            passDirection = direction,
            playerHand = playerHandInternal.toList(),
            selectedPassCards = emptySet(),
            currentTrick = emptyList(),
            lastTrick = emptyList(),
            lastTrickWinner = null,
            turnSeat = startSeat,
            heartsBroken = false,
            roundPoints = Seat.entries.associateWith { 0 },
            totalScores = existingTotals,
            statusMessage = if (initialPhase == GamePhase.PASSING) {
                "Wybierz 3 karty do wymiany (${direction.name})"
            } else {
                "Rozdanie bez wymiany. Ruch: ${startSeat.name}"
            },
            isBusy = initialPhase == GamePhase.PLAYING && startSeat != Seat.SOUTH
        )

        if (initialPhase == GamePhase.PLAYING && startSeat != Seat.SOUTH) {
            runTurnLoop()
        }
    }

    fun togglePassCard(card: Card) {
        val current = _uiState.value
        if (current.phase != GamePhase.PASSING || current.isBusy) return
        if (card !in playerHandInternal) return

        val updated = if (card in current.selectedPassCards) {
            current.selectedPassCards - card
        } else if (current.selectedPassCards.size < 3) {
            current.selectedPassCards + card
        } else {
            current.selectedPassCards
        }

        _uiState.update { it.copy(selectedPassCards = updated) }
    }

    fun confirmPass() {
        val current = _uiState.value
        if (current.phase != GamePhase.PASSING || current.selectedPassCards.size != 3) return

        val direction = current.passDirection
        val playerGiven = current.selectedPassCards.toList()
        playerHandInternal.removeAll(playerGiven)

        val botGiven = bots.mapValues { (seat, bot) ->
            val target = seat.passTarget(direction) ?: Seat.SOUTH
            bot.choose3CardsToPass(target)
        }

        val incomingToPlayer: List<Card> = when (direction) {
            PassDirection.LEFT -> botGiven[Seat.WEST].orEmpty()
            PassDirection.RIGHT -> botGiven[Seat.EAST].orEmpty()
            PassDirection.ACROSS -> botGiven[Seat.NORTH].orEmpty()
            PassDirection.HOLD -> emptyList()
        }

        val fromSeatForPlayer: Seat? = when (direction) {
            PassDirection.LEFT -> Seat.WEST
            PassDirection.RIGHT -> Seat.EAST
            PassDirection.ACROSS -> Seat.NORTH
            PassDirection.HOLD -> null
        }

        playerHandInternal.addAll(incomingToPlayer)
        playerHandInternal.sort()

        bots.forEach { (seat, bot) ->
            val target = seat.passTarget(direction)
            val received = when (target) {
                Seat.SOUTH -> playerGiven
                null -> emptyList()
                else -> botGiven[target].orEmpty()
            }
            val source = Seat.entries.find { it.passTarget(direction) == seat } ?: seat
            if (received.isNotEmpty()) {
                bot.receivePassedCards(source, received)
            } else {
                bot.evaluatePostPassStrategy()
            }
        }

        val leadSeat = findTwoOfClubsOwnerFromPlayerOrDefault(playerHandInternal, bots)

        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                playerHand = playerHandInternal.toList(),
                selectedPassCards = emptySet(),
                turnSeat = leadSeat,
                statusMessage = "Otrzymano karty od ${fromSeatForPlayer?.name ?: "nikogo"}. Wychodzi: ${leadSeat.name}",
                isBusy = leadSeat != Seat.SOUTH
            )
        }

        if (leadSeat != Seat.SOUTH) {
            runTurnLoop()
        }
    }

    fun onPlayerPlayCard(card: Card) {
        val current = _uiState.value
        if (current.phase != GamePhase.PLAYING || current.turnSeat != Seat.SOUTH || current.isBusy) return

        val legal = RulesEngine.getLegalMoves(
            hand = playerHandInternal,
            currentTrick = current.currentTrick,
            heartsBroken = current.heartsBroken,
            isFirstTrick = trickNumber == 1
        )
        if (card !in legal) {
            _uiState.update { it.copy(statusMessage = "Nielegalny ruch! Sprawdź kolor wyjścia lub zasady.") }
            return
        }

        playerHandInternal.remove(card)
        advanceAfterCardPlayed(seat = Seat.SOUTH, card = card)
    }

    private fun runTurnLoop() {
        turnLoopJob?.cancel()
        turnLoopJob = viewModelScope.launch {
            while (true) {
                val state = _uiState.value
                if (state.phase != GamePhase.PLAYING) break

                if (state.turnSeat == Seat.SOUTH) {
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Twój ruch") }
                    break
                }

                _uiState.update { it.copy(isBusy = true) }
                delay(420L)

                val botSeat = state.turnSeat
                val bot = bots.getValue(botSeat)
                val card = bot.chooseCardToPlay(
                    currentTrick = state.currentTrick,
                    isFirstTrick = trickNumber == 1
                )
                advanceAfterCardPlayed(seat = botSeat, card = card)
            }
        }
    }

    private fun advanceAfterCardPlayed(seat: Seat, card: Card) {
        val state = _uiState.value
        val updatedTrick = state.currentTrick + PlayedCard(seat, card)
        val heartsBrokenNow = state.heartsBroken || card.suit == Suit.HEARTS
        playedCardsInRound.add(card)

        if (RulesEngine.isRoundOverEarly(playedCardsInRound)) {
            if (updatedTrick.size == 4) {
                val winner = RulesEngine.determineTrickWinner(updatedTrick)
                tricksTaken.getValue(winner).addAll(updatedTrick.map { it.card })
            } else {
                val partialWinner = updatedTrick.first().seat
                tricksTaken.getValue(partialWinner).addAll(updatedTrick.map { it.card })
            }
            bots.values.forEach { it.observeTrick(updatedTrick) }
            finishRound(
                finalTrick = updatedTrick,
                winner = null,
                earlyEndReason = "Zeszły wszystkie 26 pkt (Q♠ i 13 kierów) – koniec rozdania!"
            )
            return
        }

        if (updatedTrick.size < 4) {
            val nextSeat = seat.nextClockwise()
            _uiState.update {
                it.copy(
                    playerHand = playerHandInternal.toList(),
                    currentTrick = updatedTrick,
                    turnSeat = nextSeat,
                    heartsBroken = heartsBrokenNow,
                    isBusy = nextSeat != Seat.SOUTH
                )
            }
            if (nextSeat != Seat.SOUTH && (turnLoopJob == null || turnLoopJob?.isActive == false)) {
                runTurnLoop()
            }
            return
        }

        val winner = RulesEngine.determineTrickWinner(updatedTrick)
        tricksTaken.getValue(winner).addAll(updatedTrick.map { it.card })
        bots.values.forEach { it.observeTrick(updatedTrick) }

        val currentRoundPts = Seat.entries.associateWith { s ->
            tricksTaken[s].orEmpty().sumOf { it.points }
        }

        if (trickNumber == 13 || playerHandInternal.isEmpty()) {
            finishRound(finalTrick = updatedTrick, winner = winner, earlyEndReason = null)
        } else {
            trickNumber++
            _uiState.update {
                it.copy(
                    playerHand = playerHandInternal.toList(),
                    currentTrick = emptyList(),
                    lastTrick = updatedTrick,
                    lastTrickWinner = winner,
                    turnSeat = winner,
                    heartsBroken = heartsBrokenNow,
                    roundPoints = currentRoundPts,
                    statusMessage = "Lewę bierze ${winner.name}",
                    isBusy = winner != Seat.SOUTH
                )
            }
            if (winner != Seat.SOUTH && (turnLoopJob == null || turnLoopJob?.isActive == false)) {
                runTurnLoop()
            }
        }
    }

    private fun finishRound(finalTrick: List<PlayedCard>, winner: Seat?, earlyEndReason: String?) {
        turnLoopJob?.cancel()
        val roundScores = RulesEngine.calculateRoundScores(tricksTaken)
        val newTotals = Seat.entries.associateWith { seat ->
            (_uiState.value.totalScores[seat] ?: 0) + (roundScores[seat] ?: 0)
        }
        val matchOver = newTotals.values.any { it >= 100 }

        _uiState.update {
            it.copy(
                phase = if (matchOver) GamePhase.MATCH_END else GamePhase.ROUND_END,
                playerHand = playerHandInternal.toList(),
                currentTrick = emptyList(),
                lastTrick = finalTrick,
                lastTrickWinner = winner,
                roundPoints = roundScores,
                totalScores = newTotals,
                statusMessage = earlyEndReason ?: "Koniec rozdania nr ${it.roundNumber}",
                isBusy = false
            )
        }
    }

    private fun findTwoOfClubsOwner(hands: Map<Seat, List<Card>>): Seat =
        hands.entries.find { (_, cards) -> cards.any { it.isTwoOfClubs } }?.key ?: Seat.SOUTH

    private fun findTwoOfClubsOwnerFromPlayerOrDefault(
        playerHand: List<Card>,
        bots: Map<Seat, AdvancedHeartsBot>
    ): Seat {
        if (playerHand.any { it.isTwoOfClubs }) return Seat.SOUTH
        return bots.keys.firstOrNull() ?: Seat.SOUTH
    }
}
