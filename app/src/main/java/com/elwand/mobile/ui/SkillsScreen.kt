package com.elwand.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elwand.mobile.MainViewModel
import com.elwand.mobile.SkillInfo
import com.elwand.mobile.UiState

@Composable
fun SkillsScreen(vm: MainViewModel, state: UiState) {
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        item("header") {
            ScreenHeader(
                title = "Skills",
                subtitle = "Enabled skills are injected into the agent system " +
                    "prompt. Changes apply to the next request.",
            )
        }
        if (state.skills.isEmpty()) {
            item("empty") {
                Text(
                    "No skills found.",
                    color = ElwandGray,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        state.skills.forEach { category ->
            item(key = "cat_${category.label}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = category.label,
                        color = ElwandText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "  ${category.skills.count { it.enabled }}/" +
                            "${category.skills.size}",
                        color = ElwandFaint,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            items(category.skills, key = { it.key }) { skill ->
                SkillCard(
                    skill = skill,
                    onToggle = { enabled -> vm.toggleSkill(skill.key, enabled) },
                )
            }
        }
        item("spacer") { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun SkillCard(skill: SkillInfo, onToggle: (Boolean) -> Unit) {
    Surface(
        color = ElwandSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (skill.enabled) {
                ElwandGreen.copy(alpha = 0.22f)
            } else {
                ElwandBorderSoft
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = skill.name,
                    color = ElwandText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                )
                if (skill.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = skill.description,
                        color = ElwandGray,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = skill.key,
                    color = ElwandFaint,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Switch(
                checked = skill.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ElwandBg,
                    checkedTrackColor = ElwandText,
                    uncheckedThumbColor = ElwandGray,
                    uncheckedTrackColor = ElwandSurface3,
                    uncheckedBorderColor = ElwandBorder,
                ),
            )
        }
    }
}
