package com.snitrix.snitify.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun SpotifyShortcutsGridSkeleton(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF242424))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                                    .shimmerBackground(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(75.dp)
                                        .height(11.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .shimmerBackground(RoundedCornerShape(3.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .shimmerBackground(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpotifyHomeShelvesSkeleton(
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(2) {
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(22.dp)
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .shimmerBackground(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                userScrollEnabled = false
            ) {
                items(4) {
                    Column(modifier = Modifier.width(135.dp)) {
                        Box(
                            modifier = Modifier
                                .size(135.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .shimmerBackground(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(105.dp)
                                .height(13.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .shimmerBackground(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .width(65.dp)
                                .height(11.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .shimmerBackground(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}
