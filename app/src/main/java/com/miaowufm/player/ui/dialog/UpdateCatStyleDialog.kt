package com.miaowufm.player.ui.dialog

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miaowufm.player.R

@Composable
fun UpdateCatStyleDialog(
    versionText: String,
    onLater: () -> Unit,
    onUpdate: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(0.88f),
        shape = RoundedCornerShape(28.dp),
        color = Color.White
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(18.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.update_cat_banner),
                contentDescription = null,
                modifier = Modifier.size(220.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                text = "发现新版本",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF5E4A50)
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "$versionText 已可更新",
                fontSize = 16.sp,
                color = Color(0xFF77666C)
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "修复已知问题，优化体验，新增 3 项功能",
                fontSize = 14.sp,
                color = Color(0xFF999092),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f).height(52.dp).clickable { onLater() },
                    shape = RoundedCornerShape(26.dp),
                    color = Color.White
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("稍后再说", color = Color(0xFF66565B))
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).height(52.dp).clickable { onUpdate() },
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFFFF9FA7)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("立即更新", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
