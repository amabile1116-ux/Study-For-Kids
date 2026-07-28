package com.example.studyforkids

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf

@Composable
fun StudyForKidsScreen() {

    var showWordSelect = remember { mutableStateOf(false) }
    var showPractice = remember { mutableStateOf(false)}
    var selectedWord = remember { mutableStateOf<Word?>(null) }

    if (showPractice.value && selectedWord.value != null) {
        PracticeScreen(
            word = selectedWord.value!!,
            onComplete = {
                showPractice.value = false
                showWordSelect.value = false
                selectedWord.value = null
            }
        )
    } else if (showWordSelect.value) {

        WordSelectScreen(
            onWordSelected = { word ->
                selectedWord.value = word
                showPractice.value = true
            }
        )

    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Text(
                text = "Study for Kids",
                style = MaterialTheme.typography.headlineLarge
            )

            Spacer(
                modifier = Modifier.height(30.dp)
            )

            Button(
                onClick = {
                    showWordSelect.value = true
                }
            ) {
                Text("はじめる")
            }
        }
    }
}