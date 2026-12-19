// Copyright 2026 notef
// SPDX-License-Identifier: Apache-2.0

package gg.neighbor.musedive.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import gg.neighbor.musedive.R
import gg.neighbor.musedive.talk.VoiceChoice
import gg.neighbor.musedive.ui.theme.Key
import gg.neighbor.musedive.ui.theme.Module
import gg.neighbor.musedive.ui.theme.SectionHeading
import gg.neighbor.musedive.ui.theme.Signal
import gg.neighbor.musedive.ui.theme.Space

@Composable
fun VoicePicker(code: String = "02") {
    val context = LocalContext.current
    var dad by remember { mutableStateOf(VoiceChoice.dadVoice(context)) }
    SectionHeading(code, stringResource(R.string.details_voice))
    Module {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            for ((value, label) in listOf(true to R.string.voice_dad, false to R.string.voice_system)) {
                val active = dad == value
                Key(
                    stringResource(label),
                    onClick = {
                        dad = value
                        VoiceChoice.choose(context, value)
                    },
                    modifier = Modifier.weight(1f).semantics { selected = active },
                    fill = if (active) Signal.hero else null,
                )
            }
        }
    }
}
