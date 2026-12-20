package com.pocketkb.android.ui

import androidx.compose.runtime.Composable

internal val guideEnabled = false
@Composable internal fun GuideEntry(openReview: () -> Unit, open: (Boolean) -> Unit) = Unit
@Composable internal fun DisasterGuide(initialAi: Boolean, candidateReview: Boolean, back: () -> Unit) = Unit
