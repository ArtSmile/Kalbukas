package app.kalbukas.ui.lesson.exercises

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/** A list of tile indices that `rememberSaveable` can keep across rotation (lists of Int are bundleable). */
fun mutableListStateOf(): MutableState<List<Int>> = mutableStateOf(emptyList())
