package com.hearts.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hearts.domain.engine.RulesEngine
import com.hearts.domain.model.Card
import com.hearts.domain.model.PassDirection
import com.hearts.domain.model.PlayedCard
import com.hearts.domain.model.Seat
import com.hearts.domain.model.Suit

@Composable
fun HeartsTableScreen(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsState()

    val legalMoves: Set<Card> = remember(
        state.phase,
        state.turnSeat,
        state.playerHand,
        state.currentTrick,
        state.heartsBroken,
        state.roundNumber
    ) {
        if (state.phase == GamePhase.PLAYING && state.turnSeat == Seat.SOUTH) {
            val isFirstTrick = state.roundPoints.values.sum() == 0 &&
                state.lastTrick.isEmpty() &&
                state.currentTrick.size < 4
            RulesEngine.getLegalMoves(
                hand = state.playerHand,
                currentTrick = state.currentTrick,
                heartsBroken = state.heartsBroken,
                isFirstTrick = isFirstTrick
            ).toSet()
        } else {
            emptySet()
        }
    }

    val feltBrush = Brush.radialGradient(
        colors = listOf(Color(0xFF1F6B46), Color(0xFF0E3522))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TopHudBar(state = state, onRestart = viewModel::startNewMatch)

            TableArena(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp)
            )

            PhaseActionPanel(
                state = state,
                onConfirmPass = viewModel::confirmPass,
                onNextRound = viewModel::startNextRound
            )

            PlayerHandDock(
                state = state,
                legalMoves = legalMoves,
                onCardClick = { card ->
                    when (state.phase) {
                        GamePhase.PASSING -> viewModel.togglePassCard(card)
                        GamePhase.PLAYING -> viewModel.onPlayerPlayCard(card)
                        else -> Unit
                    }
                }
            )
        }
    }
}

@Composable
private fun TopHudBar(state: GameUiState, onRestart: () -> Unit) {
    val passLabel = when (state.passDirection) {
        PassDirection.LEFT -> "Wymiana: W lewo (→ W)"
        PassDirection.RIGHT -> "Wymiana: W prawo (→ E)"
        PassDirection.ACROSS -> "Wymiana: Na wprost (→ N)"
        PassDirection.HOLD -> "Bez wymiany"
    }

    Surface(
        color = Color(0xFF092216).copy(alpha = 0.9f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF398C62).copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "KIERKI • Rozdanie #${state.roundNumber}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = passLabel,
                    color = Color(0xFFA5D6A7),
                    fontSize = 11.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (state.heartsBroken) Color(0xFF7F1D1D) else Color(0xFF134E34),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = if (state.heartsBroken) "♥ Łamane" else "♥ Zamknięte",
                        color = if (state.heartsBroken) Color(0xFFFFCDD2) else Color(0xFFC8E6C9),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Reset",
                    color = Color.White70,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable(onClick = onRestart)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TableArena(
    state: GameUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        SeatHudCard(
            seat = Seat.NORTH,
            title = "Północ (N)",
            roundPts = state.roundPoints[Seat.NORTH] ?: 0,
            totalPts = state.totalScores[Seat.NORTH] ?: 0,
            isTurn = state.turnSeat == Seat.NORTH && state.phase == GamePhase.PLAYING
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SeatHudCard(
                seat = Seat.WEST,
                title = "Zachód (W)",
                roundPts = state.roundPoints[Seat.WEST] ?: 0,
                totalPts = state.totalScores[Seat.WEST] ?: 0,
                isTurn = state.turnSeat == Seat.WEST && state.phase == GamePhase.PLAYING
            )

            CenterTrickBoard(
                currentTrick = state.currentTrick,
                lastTrick = state.lastTrick,
                lastTrickWinner = state.lastTrickWinner,
                statusMessage = state.statusMessage,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            )

            SeatHudCard(
                seat = Seat.EAST,
                title = "Wschód (E)",
                roundPts = state.roundPoints[Seat.EAST] ?: 0,
                totalPts = state.totalScores[Seat.EAST] ?: 0,
                isTurn = state.turnSeat == Seat.EAST && state.phase == GamePhase.PLAYING
            )
        }

        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun SeatHudCard(
    seat: Seat,
    title: String,
    roundPts: Int,
    totalPts: Int,
    isTurn: Boolean
) {
    val bgColor = if (isTurn) Color(0xFF2E7D32) else Color(0xFF0C2A1B).copy(alpha = 0.88f)
    val borderColor = if (isTurn) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.18f)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isTurn) 2.dp else 1.dp, borderColor),
        shadowElevation = if (isTurn) 6.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isTurn) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(Color(0xFFFFD54F), CircleShape)
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Runda: $roundPts",
                color = if (roundPts > 0) Color(0xFFFFAB91) else Color(0xFFB2DFDB),
                fontSize = 11.sp,
                fontWeight = if (roundPts > 0) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = "Suma: $totalPts",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun CenterTrickBoard(
    currentTrick: List<PlayedCard>,
    lastTrick: List<PlayedCard>,
    lastTrickWinner: Seat?,
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val showingLast = currentTrick.isEmpty() && lastTrick.isNotEmpty()
    val cardsToShow = currentTrick.ifEmpty { lastTrick }

    Surface(
        color = Color(0xFF0B2619).copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFF43A047).copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = statusMessage,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2
            )

            if (showingLast && lastTrickWinner != null) {
                Text(
                    text = "Ostatnia lewa: ${lastTrickWinner.name}",
                    color = Color(0xFFFFE082),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val orderedSeats = listOf(Seat.NORTH, Seat.WEST, Seat.EAST, Seat.SOUTH)
                orderedSeats.forEach { slotSeat ->
                    val played = cardsToShow.find { it.seat == slotSeat }
                    if (played != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = slotSeat.name.first().toString(),
                                color = Color.White70,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            MiniCardView(
                                card = played.card,
                                dimmed = showingLast
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = slotSeat.name.first().toString(),
                                color = Color.White30,
                                fontSize = 10.sp
                            )
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(60.dp)
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCardView(card: Card, dimmed: Boolean) {
    val isRed = card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS
    val ink = if (isRed) Color(0xFFC62828) else Color(0xFF161616)

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.2f)),
        shadowElevation = 3.dp,
        modifier = Modifier
            .width(42.dp)
            .height(60.dp)
            .alpha(if (dimmed) 0.72f else 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = card.rank.label,
                color = ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = card.suit.symbol,
                color = ink,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PhaseActionPanel(
    state: GameUiState,
    onConfirmPass: () -> Unit,
    onNextRound: () -> Unit
) {
    when (state.phase) {
        GamePhase.PASSING -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wybrano do wymiany: ${state.selectedPassCards.size} / 3",
                    color = Color(0xFFFFF59D),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = onConfirmPass,
                    enabled = state.selectedPassCards.size == 3 && !state.isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFFB300),
                        contentColor = Color(0xFF1A1A1A)
                    )
                ) {
                    Text("Wymień karty", fontWeight = FontWeight.Bold)
                }
            }
        }

        GamePhase.ROUND_END, GamePhase.MATCH_END -> {
            val isMatchEnd = state.phase == GamePhase.MATCH_END
            val winnerSeat = state.totalScores.minByOrNull { it.value }?.key

            Surface(
                color = Color(0xFF081F14).copy(alpha = 0.95f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isMatchEnd) {
                                "Koniec meczu! Wygrywa: ${winnerSeat?.name ?: ""}"
                            } else {
                                "Podsumowanie rozdania #${state.roundNumber}"
                            },
                            color = Color(0xFFFFE082),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onNextRound,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isMatchEnd) "Nowy mecz" else "Dalej",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Seat.entries.forEach { seat ->
                            val rPts = state.roundPoints[seat] ?: 0
                            val tPts = state.totalScores[seat] ?: 0
                            Text(
                                text = "${seat.name.first()}: +$rPts ($tPts)",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        GamePhase.PLAYING -> {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PlayerHandDock(
    state: GameUiState,
    legalMoves: Set<Card>,
    onCardClick: (Card) -> Unit
) {
    val myRoundPts = state.roundPoints[Seat.SOUTH] ?: 0
    val myTotalPts = state.totalScores[Seat.SOUTH] ?: 0
    val isMyTurn = state.phase == GamePhase.PLAYING && state.turnSeat == Seat.SOUTH && !state.isBusy

    Surface(
        color = Color(0xFF092317).copy(alpha = 0.92f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isMyTurn) 2.dp else 1.dp,
            color = if (isMyTurn) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(top = 8.dp, bottom = 10.dp, start = 8.dp, end = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isMyTurn) "TY (S) • Twój ruch" else "TY (S)",
                    color = if (isMyTurn) Color(0xFFFFE082) else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Runda: $myRoundPts pkt  |  Suma: $myTotalPts pkt",
                    color = Color(0xFFC8E6C9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy((-8).dp)
            ) {
                state.playerHand.forEachIndexed { index, card ->
                    val isSelected = card in state.selectedPassCards
                    val isLegalInPlay = state.phase != GamePhase.PLAYING ||
                        state.turnSeat != Seat.SOUTH ||
                        card in legalMoves

                    HandCardView(
                        card = card,
                        selected = isSelected,
                        enabled = isLegalInPlay && state.phase != GamePhase.ROUND_END && state.phase != GamePhase.MATCH_END,
                        onClick = { onCardClick(card) },
                        modifier = Modifier.zIndex(if (isSelected) 10f else index.toFloat())
                    )
                }
            }
        }
    }
}

@Composable
private fun HandCardView(
    card: Card,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRed = card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS
    val rankColor = if (isRed) Color(0xFFC62828) else Color(0xFF181818)
    val isPenaltyHighlight = card.isQueenOfSpades

    Surface(
        color = when {
            selected -> Color(0xFFFFFDE7)
            !enabled -> Color(0xFFE0E0E0)
            else -> Color.White
        },
        border = BorderStroke(
            width = when {
                selected -> 2.5.dp
                isPenaltyHighlight -> 2.dp
                else -> 1.dp
            },
            color = when {
                selected -> Color(0xFFFFB300)
                isPenaltyHighlight -> Color(0xFFD32F2F)
                else -> Color.Black.copy(alpha = 0.25f)
            }
        ),
        shape = RoundedCornerShape(9.dp),
        shadowElevation = if (selected) 10.dp else 4.dp,
        modifier = modifier
            .width(66.dp)
            .height(98.dp)
            .offset(y = if (selected) (-10).dp else 0.dp)
            .alpha(if (enabled) 1f else 0.58f)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.rank.label,
                    color = rankColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = card.suit.symbol,
                    color = rankColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = card.suit.symbol,
                color = rankColor,
                fontSize = 26.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = if (card.isQueenOfSpades) "13p" else if (card.suit == Suit.HEARTS) "1p" else "",
                color = Color(0xFFD32F2F),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
