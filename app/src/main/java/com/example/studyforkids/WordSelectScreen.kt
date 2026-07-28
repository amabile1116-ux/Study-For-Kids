package com.example.studyforkids

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp


@Composable
fun WordSelectScreen(
    onWordSelected: (Word) -> Unit
) {

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = "れんしゅうすることばをえらんでね",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(
            modifier = Modifier.height(30.dp)
        )

        Button(
            onClick = {
                onWordSelected(
                    WordData.words[0]
                )
            }
        ) {
            Text("🐱 にいな")
        }

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        Button(
            onClick = {
                onWordSelected(
                    WordData.words[1]
                )
            }
        ) {
            Text("🍎 ママ")
        }

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        Button(
            onClick = {
                onWordSelected(
                    WordData.words[2]
                )
            }
        ) {
            Text("🚗 パパ")
        }

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        Button(
            onClick = {
                onWordSelected(
                    WordData.words[3]
                )
            }
        ) {
            Text("🍎 はんな")
        }
    }
}