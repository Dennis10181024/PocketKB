package com.pocketkb.android.ui

import androidx.compose.runtime.Composable

@Composable
internal fun EmergencyOfflineEntry(guides: @Composable (entry: (@Composable () -> Unit)?) -> Unit) =
    guides(null)
