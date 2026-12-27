package com.budgetcircles.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.budgetcircles.app.ui.theme.BudgetPalette

private data class TutorialCardPage(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val description: String,
    val detailTip: String,
    val accentColor: Color
)

/**
 * First-launch gesture & navigation tutorial overlay replacing the permanent bottom swipe strip.
 * Floats cleanly above the user's live dashboard so they can see their real concentric circles,
 * and can be replayed anytime from Settings.
 */
@Composable
fun TutorialOverlay(
    isDualPaneFold: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = remember(isDualPaneFold) {
        listOf(
            TutorialCardPage(
                icon = Icons.Rounded.TouchApp,
                badge = "TAP THE CIRCLES",
                title = "Swap Week & Month, or Enter Amounts",
                description = if (isDualPaneFold) {
                    "Tap on the colored rings to swap outer (Week) and inner (Month). Your ATM keypad stays docked on the right half of your unfolded screen."
                } else {
                    "Tap directly on the colored rings to swap outer (Week) and inner (Month). Tap inside the center of the circles—or any category—to open the ATM keypad."
                },
                detailTip = "ATM keypad auto-formats cents: typing 1 2 5 0 enters $12.50.",
                accentColor = BudgetPalette.BudgetAccent
            ),
            TutorialCardPage(
                icon = Icons.Rounded.SwipeUp,
                badge = "SWIPE UP",
                title = "Expand All Categories",
                description = "Swipe up anywhere on the screen to glide the concentric circles to the top-left corner and reveal your full scrollable list of categories.",
                detailTip = "Swipe back down or tap the tiny top-left circles to return.",
                accentColor = Color(0xFFA78BFA)
            ),
            TutorialCardPage(
                icon = Icons.Rounded.SwipeLeft,
                badge = "SWIPE LEFT",
                title = "Toggle Budget ↔ Savings",
                description = "Swipe left anytime to switch between Budget Mode (blue) and Savings Mode (green). Budget tracks what's left; Savings fills up to close the circles.",
                detailTip = "Linked categories auto-add to Savings whenever you subtract from Budget.",
                accentColor = BudgetPalette.SavingsAccent
            ),
            TutorialCardPage(
                icon = Icons.Rounded.SwipeRight,
                badge = "SWIPE RIGHT",
                title = "View Your History",
                description = "Swipe right from Budget Mode to view Transactions, or swipe right from Savings Mode to view Savings Contributions.",
                detailTip = "Tap the top-right gear anytime to edit categories or replay this guide.",
                accentColor = Color(0xFFFBBF24)
            )
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val currentPage = pages[pageIndex]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {} // Intercept touches behind modal
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BudgetPalette.BudgetBgMid,
            border = BorderStroke(1.5.dp, currentPage.accentColor.copy(alpha = 0.65f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .pointerInput(pageIndex) {
                    var totalDx = 0f
                    var handled = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDx = 0f
                            handled = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            if (handled) return@detectHorizontalDragGestures
                            totalDx += dragAmount
                            if (totalDx < -70f && pageIndex < pages.lastIndex) {
                                handled = true
                                pageIndex += 1
                            } else if (totalDx > 70f && pageIndex > 0) {
                                handled = true
                                pageIndex -= 1
                            }
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row with Quick Tour title and Skip button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Gesture Guide",
                        style = MaterialTheme.typography.labelLarge,
                        color = BudgetPalette.TextSecondary
                    )
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge,
                            color = BudgetPalette.TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                AnimatedContent(
                    targetState = pageIndex,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { it / 2 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 2 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 2 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 2 } + fadeOut())
                        }
                    },
                    label = "tutorialPage"
                ) { idx ->
                    val page = pages[idx]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Accent icon emblem
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(page.accentColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = page.icon,
                                contentDescription = null,
                                tint = page.accentColor,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            shape = CircleShape,
                            color = page.accentColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, page.accentColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = page.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = page.accentColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = BudgetPalette.TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = page.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = BudgetPalette.TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = page.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = page.detailTip,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BudgetPalette.TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Page dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.forEachIndexed { idx, page ->
                        val active = idx == pageIndex
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) page.accentColor else Color.White.copy(alpha = 0.22f)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Bottom navigation row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pageIndex > 0) {
                        OutlinedButton(
                            onClick = { pageIndex -= 1 },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .weight(0.42f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = BudgetPalette.TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back", color = BudgetPalette.TextPrimary)
                        }
                    }

                    val isLast = pageIndex == pages.lastIndex
                    Button(
                        onClick = {
                            if (isLast) onDismiss() else pageIndex += 1
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = currentPage.accentColor,
                            contentColor = Color(0xFF041423)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (isLast) "Start Budgeting" else "Next",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
