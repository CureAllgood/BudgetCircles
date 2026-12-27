package com.budgetcircles.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budgetcircles.app.domain.BudgetMath
import com.budgetcircles.app.model.AppMode
import com.budgetcircles.app.model.BudgetCategory
import com.budgetcircles.app.ui.CategoryIcons
import com.budgetcircles.app.ui.theme.BudgetPalette

/**
 * ATM-style auto-cents numpad matching Slide 3 and user requirements:
 * - Top button shows the selected category with accent color matching category color.
 * - Textbox right below the category button lets the user attach a note.
 * - ATM auto-cents amount display (typing 1-2-5-0 -> $12.50) with backspace button on the display.
 * - Exact 4x3 keypad: 1-9, +/-, 0, and "Enter" (text word, not a symbol).
 * - +/- defaults to subtract (-) in Budget mode and add (+) in Savings mode.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NumpadPanel(
    mode: AppMode,
    categories: List<BudgetCategory>,
    selectedCategory: BudgetCategory?,
    linkedSavingsCategory: BudgetCategory?,
    amountCents: Long,
    isAddition: Boolean,
    note: String,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onToggleSign: () -> Unit,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    var showCategoryPicker by remember { mutableStateOf(false) }

    val targetAccent = selectedCategory?.let { Color(it.colorArgb) }
        ?: if (mode == AppMode.BUDGET) BudgetPalette.BudgetAccent else BudgetPalette.SavingsAccent
    val categoryAccent by animateColorAsState(targetValue = targetAccent, label = "categoryAccent")

    val signColor by animateColorAsState(
        targetValue = if (isAddition) BudgetPalette.AddEmerald else BudgetPalette.SubtractCoral,
        label = "signColor"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top header: optional back button + Category selector button + Note field
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(BudgetPalette.CardGlass)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to circles",
                            tint = BudgetPalette.TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }

                // Category Selector Button (accent color matches category color)
                Surface(
                    onClick = { if (categories.isNotEmpty()) showCategoryPicker = true },
                    shape = RoundedCornerShape(16.dp),
                    color = categoryAccent.copy(alpha = 0.18f),
                    border = BorderStroke(2.dp, categoryAccent),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(categoryAccent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryIcons.iconFor(selectedCategory?.iconKey ?: "star"),
                                    contentDescription = null,
                                    tint = categoryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedCategory?.name ?: "No Categories",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BudgetPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (mode == AppMode.BUDGET) "Budget category" else "Savings goal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = categoryAccent.copy(alpha = 0.9f),
                                    maxLines = 1
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change category",
                            tint = categoryAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Note Textbox directly below the category button
            OutlinedTextField(
                value = note,
                onValueChange = onNoteChanged,
                placeholder = {
                    Text(
                        text = if (mode == AppMode.BUDGET) "Attach a note to this purchase..." else "Attach a note to this contribution...",
                        color = BudgetPalette.TextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = categoryAccent.copy(alpha = 0.85f)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = categoryAccent,
                    unfocusedBorderColor = categoryAccent.copy(alpha = 0.35f),
                    focusedTextColor = BudgetPalette.TextPrimary,
                    unfocusedTextColor = BudgetPalette.TextPrimary,
                    cursorColor = categoryAccent,
                    focusedContainerColor = Color.Black.copy(alpha = 0.22f),
                    unfocusedContainerColor = Color.Black.copy(alpha = 0.16f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ATM-style Amount Display with Backspace button right on the display
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.26f),
                border = BorderStroke(1.dp, signColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Sign badge
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleSign()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = signColor.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, signColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (isAddition) "+ ADD" else "− SUB",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = signColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    // ATM formatted amount
                    val prefix = if (isAddition) "+" else "-"
                    Text(
                        text = "$prefix${BudgetMath.formatCents(amountCents)}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (amountCents == 0L) BudgetPalette.TextMuted else BudgetPalette.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )

                    // Backspace button on the display (long press clears)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(BudgetPalette.CardGlass)
                            .combinedClickable(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBackspace()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClear()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace digit (long press to clear)",
                            tint = if (amountCents > 0L) BudgetPalette.TextPrimary else BudgetPalette.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Linked Savings live callout when subtracting from a linked Budget category
            AnimatedVisibility(visible = mode == AppMode.BUDGET && !isAddition && linkedSavingsCategory != null) {
                linkedSavingsCategory?.let { savingsCat ->
                    val amountPreview = if (amountCents > 0L) BudgetMath.formatCents(amountCents) else "amount"
                    Row(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BudgetPalette.AddEmerald.copy(alpha = 0.16f))
                            .border(
                                1.dp,
                                BudgetPalette.AddEmerald.copy(alpha = 0.4f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowOutward,
                            contentDescription = null,
                            tint = BudgetPalette.AddEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Also adds $amountPreview to ${savingsCat.name} savings",
                            style = MaterialTheme.typography.labelSmall,
                            color = BudgetPalette.AddEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Exact 4x3 Numpad Grid: 1 2 3 / 4 5 6 / 7 8 9 / +- 0 Enter
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val digitRows = listOf(
                listOf(1, 2, 3),
                listOf(4, 5, 6),
                listOf(7, 8, 9)
            )
            digitRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { digit ->
                        NumpadKey(
                            label = digit.toString(),
                            containerColor = BudgetPalette.CardGlass,
                            borderColor = Color.White.copy(alpha = 0.14f),
                            textColor = BudgetPalette.TextPrimary,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDigit(digit)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            // Bottom row: +- | 0 | Enter (text word "Enter", NOT a symbol!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NumpadKey(
                    label = "+/−",
                    containerColor = signColor.copy(alpha = 0.22f),
                    borderColor = signColor.copy(alpha = 0.65f),
                    textColor = signColor,
                    fontSizeSp = 22,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSign()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                NumpadKey(
                    label = "0",
                    containerColor = BudgetPalette.CardGlass,
                    borderColor = Color.White.copy(alpha = 0.14f),
                    textColor = BudgetPalette.TextPrimary,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDigit(0)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                val enterEnabled = amountCents > 0L && selectedCategory != null
                NumpadKey(
                    label = "Enter",
                    containerColor = if (enterEnabled) categoryAccent else categoryAccent.copy(alpha = 0.25f),
                    borderColor = if (enterEnabled) categoryAccent else categoryAccent.copy(alpha = 0.4f),
                    textColor = if (enterEnabled) Color(0xFF04121F) else BudgetPalette.TextSecondary,
                    fontSizeSp = 19,
                    onClick = {
                        if (enterEnabled) {
                            focusManager.clearFocus()
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEnter()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }

    if (showCategoryPicker) {
        ModalBottomSheet(
            onDismissRequest = { showCategoryPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = if (mode == AppMode.BUDGET) BudgetPalette.BudgetBgMid else BudgetPalette.SavingsBgMid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (mode == AppMode.BUDGET) "Choose Budget Category" else "Choose Savings Goal",
                    style = MaterialTheme.typography.titleLarge,
                    color = BudgetPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    items(categories, key = { it.id }) { cat ->
                        val catColor = Color(cat.colorArgb)
                        val isSelected = cat.id == selectedCategory?.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) catColor.copy(alpha = 0.24f) else BudgetPalette.CardGlass,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) catColor else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectCategory(cat.id)
                                    showCategoryPicker = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.24f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIcons.iconFor(cat.iconKey),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BudgetPalette.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = catColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumpadKey(
    label: String,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    fontSizeSp: Int = 26,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1
            )
        }
    }
}
