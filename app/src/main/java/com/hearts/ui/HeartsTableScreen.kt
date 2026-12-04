package com.hearts.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hearts.domain.engine.RulesEngine
import com.hearts.domain.model.Card
import com.hearts.domain.model.PassDirection
import com.hearts.domain.model.PlayedCard
import com.hearts.domain.model.Seat
import com.hearts.domain.model.Suit
import kotlin.math.abs
import kotlin.random.Random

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF092015))
    ) {
        FeltTableBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
private fun FeltTableBackground(modifier: Modifier = Modifier) {
    val specks = remember {
        val rng = Random(42)
        List(260) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                rng.nextFloat() * 0.06f + 0.02f
            )
        }
    }

    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF237A50),
                    Color(0xFF144D32),
                    Color(0xFF0A2618)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.44f),
                radius = size.maxDimension * 0.72f
            )
        )

        specks.forEach { (fx, fy, alphaVal) ->
            drawCircle(
                color = Color.White.copy(alpha = alphaVal),
                radius = 1.4.dp.toPx(),
                center = Offset(size.width * fx, size.height * fy)
            )
        }

        val inset = 8.dp.toPx()
        drawRoundRect(
            color = Color(0xFF66BB6A).copy(alpha = 0.14f),
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(
                (size.width - inset * 2f).coerceAtLeast(0f),
                (size.height - inset * 2f).coerceAtLeast(0f)
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx(), 18.dp.toPx()),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
        )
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
        color = Color(0xFF081F14).copy(alpha = 0.92f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.35f)),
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
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.heartsBroken) Color(0xFFEF9A9A).copy(alpha = 0.4f)
                        else Color(0xFFA5D6A7).copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = if (state.heartsBroken) "♥ Łamane" else "♥ Zamknięte",
                        color = if (state.heartsBroken) Color(0xFFFFCDD2) else Color(0xFFC8E6C9),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onRestart)
                ) {
                    Text(
                        text = "Reset",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
            title = "PÓŁNOC (N)",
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
                title = "ZACHÓD (W)",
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
                title = "WSCHÓD (E)",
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
    title: String,
    roundPts: Int,
    totalPts: Int,
    isTurn: Boolean
) {
    val bgColor = if (isTurn) Color(0xFF236434).copy(alpha = 0.96f) else Color(0xFF081F14).copy(alpha = 0.88f)
    val borderColor = if (isTurn) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.16f)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(if (isTurn) 2.dp else 1.dp, borderColor),
        shadowElevation = if (isTurn) 8.dp else 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                    color = if (isTurn) Color(0xFFFFF59D) else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Runda: $roundPts pkt",
                color = if (roundPts > 0) Color(0xFFFF8A80) else Color(0xFFA5D6A7),
                fontSize = 11.sp,
                fontWeight = if (roundPts > 0) FontWeight.Bold else FontWeight.Normal
            )
            Text(
                text = "Suma: $totalPts pkt",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 10.sp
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

    val currentWinnerSeat: Seat? = remember(currentTrick) {
        if (currentTrick.isEmpty()) null
        else {
            val leadSuit = currentTrick.first().card.suit
            currentTrick.filter { it.card.suit == leadSuit }.maxByOrNull { it.card.rank.value }?.seat
        }
    }

    Surface(
        color = Color(0xFF071C12).copy(alpha = 0.78f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF81C784).copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = statusMessage,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2
            )

            if (showingLast && lastTrickWinner != null) {
                Text(
                    text = "Ostatnia lewa: ${lastTrickWinner.name}",
                    color = Color(0xFFFFE082),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(7.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val orderedSeats = listOf(Seat.NORTH, Seat.WEST, Seat.EAST, Seat.SOUTH)
                orderedSeats.forEach { slotSeat ->
                    val played = cardsToShow.find { it.seat == slotSeat }
                    val isLeadingCard = !showingLast && played != null && slotSeat == currentWinnerSeat
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = slotSeat.name.first().toString(),
                            color = if (isLeadingCard) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.70f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (played != null) {
                            MiniCardView(
                                card = played.card,
                                dimmed = showingLast,
                                highlighted = isLeadingCard
                            )
                        } else {
                            EmptyCardSlot(width = 44.dp, height = 64.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCardSlot(width: Dp, height: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(7.dp))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.30f),
                shape = RoundedCornerShape(7.dp)
            )
    )
}

@Composable
private fun MiniCardView(card: Card, dimmed: Boolean, highlighted: Boolean) {
    val isRed = card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS
    val ink = if (isRed) Color(0xFFC62828) else Color(0xFF161616)

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) Color(0xFFFFB300) else Color.Black.copy(alpha = 0.22f)
        ),
        shadowElevation = if (highlighted) 6.dp else 3.dp,
        modifier = Modifier
            .width(44.dp)
            .height(64.dp)
            .alpha(if (dimmed) 0.70f else 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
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
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = card.suit.symbol,
                color = ink.copy(alpha = 0.75f),
                fontSize = 9.sp,
                textAlign = TextAlign.End,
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
            Surface(
                color = Color(0xFF081F14).copy(alpha = 0.9f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Do wymiany: ${state.selectedPassCards.size} / 3 kart",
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
                        Text("Wymień karty", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        GamePhase.ROUND_END, GamePhase.MATCH_END -> {
            val isMatchEnd = state.phase == GamePhase.MATCH_END
            val winnerSeat = state.totalScores.minByOrNull { it.value }?.key

            Surface(
                color = Color(0xFF071A11).copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFFD54F).copy(alpha = 0.7f)),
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
                                "Koniec rozdania #${state.roundNumber}"
                            },
                            color = Color(0xFFFFE082),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = onNextRound,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFB300),
                                contentColor = Color(0xFF1A1A1A)
                            ),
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
                            Surface(
                                color = Color.White.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${seat.name.first()}: +$rPts (Σ$tPts)",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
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
        color = Color(0xFF081F14).copy(alpha = 0.93f),
        shape = RoundedCornerShape(15.dp),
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

            val handSize = state.playerHand.size
            val midIndex = (handSize - 1) / 2f

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 10.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy((-10).dp),
                verticalAlignment = Alignment.Bottom
            ) {
                state.playerHand.forEachIndexed { index, card ->
                    val isSelected = card in state.selectedPassCards
                    val isLegalInPlay = state.phase != GamePhase.PLAYING ||
                        state.turnSeat != Seat.SOUTH ||
                        card in legalMoves
                    val isEnabled = isLegalInPlay &&
                        state.phase != GamePhase.ROUND_END &&
                        state.phase != GamePhase.MATCH_END

                    val normalizedOffset = if (handSize > 1) (index - midIndex) / midIndex else 0f
                    val fanTilt = normalizedOffset * 3.2f
                    val fanArcLift = (abs(normalizedOffset) * 3f).dp

                    HandCardView(
                        card = card,
                        selected = isSelected,
                        enabled = isEnabled,
                        tiltDegrees = fanTilt,
                        arcLift = fanArcLift,
                        onClick = { onCardClick(card) },
                        modifier = Modifier.zIndex(if (isSelected) 20f else index.toFloat())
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
    tiltDegrees: Float,
    arcLift: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRed = card.suit == Suit.HEARTS || card.suit == Suit.DIAMONDS
    val rankColor = if (isRed) Color(0xFFC62828) else Color(0xFF171717)
    val isQueenOfSpades = card.isQueenOfSpades

    val liftOffset by animateDpAsState(
        targetValue = if (selected) 12.dp else arcLift,
        label = "cardLift"
    )

    Surface(
        color = when {
            selected -> Color(0xFFFFFDE7)
            !enabled -> Color(0xFFE2E2E2)
            else -> Color.White
        },
        border = BorderStroke(
            width = when {
                selected -> 2.5.dp
                isQueenOfSpades -> 2.dp
                else -> 1.dp
            },
            color = when {
                selected -> Color(0xFFFFB300)
                isQueenOfSpades -> Color(0xFFD32F2F)
                else -> Color.Black.copy(alpha = 0.24f)
            }
        ),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = if (selected) 10.dp else 4.dp,
        modifier = modifier
            .width(68.dp)
            .height(102.dp)
            .offset(y = -liftOffset)
            .graphicsLayer {
                rotationZ = if (selected) 0f else tiltDegrees
            }
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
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
                fontSize = 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeText = when {
                    card.isQueenOfSpades -> "13p"
                    card.suit == Suit.HEARTS -> "1p"
                    else -> ""
                }
                Text(
                    text = badgeText,
                    color = Color(0xFFD32F2F),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = card.suit.symbol,
                    color = rankColor.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }
    }
}
