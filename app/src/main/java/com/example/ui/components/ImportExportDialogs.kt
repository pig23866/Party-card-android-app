package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AnswerCard
import com.example.data.QuestionCard
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.io.InputStreamReader

@Composable
fun ImportExportDialogs(
    showExport: Boolean,
    showImport: Boolean,
    answers: List<AnswerCard>,
    questions: List<QuestionCard>,
    onDismissExport: () -> Unit,
    onDismissImport: () -> Unit,
    onImportSuccess: (answersCount: Int, questionsCount: Int, skippedCount: Int) -> Unit,
    onImportData: (List<String>, List<Triple<String, String, String>>) -> Unit
) {
    val context = LocalContext.current
    val chunkSize = 600

    if (showExport) {
        val allDataChunks = remember(answers, questions) {
            val chunks = mutableListOf<String>()
            val answerChunks = answers.chunked(chunkSize)
            val questionChunks = questions.chunked(chunkSize)
            
            val maxParts = maxOf(answerChunks.size, questionChunks.size)
            for (i in 0 until maxParts) {
                val obj = JSONObject()
                val ansArr = JSONArray()
                if (i < answerChunks.size) {
                    answerChunks[i].forEach { ansArr.put(it.text) }
                }
                
                val qArr = JSONArray()
                if (i < questionChunks.size) {
                    questionChunks[i].forEach { q ->
                        val qObj = JSONObject()
                        qObj.put("a", q.segmentA)
                        qObj.put("b", q.segmentB)
                        qObj.put("c", q.segmentC)
                        qArr.put(qObj)
                    }
                }
                obj.put("answers", ansArr)
                obj.put("questions", qArr)
                chunks.add(obj.toString())
            }
            if (chunks.isEmpty()) chunks.add("{\"answers\":[],\"questions\":[]}")
            chunks
        }

        var currentChunkToSave = remember { -1 }

        val saveFileLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null && currentChunkToSave >= 0) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        OutputStreamWriter(out).use { writer ->
                            writer.write(allDataChunks[currentChunkToSave])
                        }
                    }
                    Toast.makeText(context, "檔案儲存成功", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "檔案寫入失敗", Toast.LENGTH_SHORT).show()
                }
            }
            currentChunkToSave = -1
        }

        val saveHtmlLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/html")
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        OutputStreamWriter(out).use { writer ->
                            val html = buildString {
                                append("<html><head><meta charset='UTF-8'><title>卡牌預覽</title>")
                                append("<style>body{font-family:sans-serif; padding: 20px;} .card{border: 1px solid #ccc; padding: 10px; margin: 5px; border-radius: 8px; display: inline-block;}</style>")
                                append("</head><body>")
                                append("<h1>卡牌預覽</h1>")
                                append("<h2>答案卡 (${answers.size})</h2> <div>")
                                answers.forEach { a -> append("<div class='card'>${a.text}</div>") }
                                append("</div><h2>題目卡 (${questions.size})</h2> <div>")
                                questions.forEach { q -> 
                                    val qText = listOf(q.segmentA, q.segmentB, q.segmentC).filter { it.isNotEmpty() }.joinToString(" O O ")
                                    append("<div class='card'>${qText}</div>") 
                                }
                                append("</div></body></html>")
                            }
                            writer.write(html)
                        }
                    }
                    Toast.makeText(context, "HTML 預覽儲存成功", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "檔案寫入失敗", Toast.LENGTH_SHORT).show()
                }
            }
        }

        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("匯出卡牌", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("卡牌資料將分為 ${allDataChunks.size} 個分包。")
                    Spacer(modifier = Modifier.height(16.dp))
                    allDataChunks.forEachIndexed { index, data ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("分包 ${index + 1}")
                            Row {
                                TextButton(onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Deck Chunk", data)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "已複製到剪貼簿", Toast.LENGTH_SHORT).show()
                                }) { Text("複製") }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(onClick = {
                                    currentChunkToSave = index
                                    saveFileLauncher.launch("deck_chunk_${index + 1}.json")
                                }) { Text("儲存 JSON", color = MaterialTheme.colorScheme.onPrimary) }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        saveHtmlLauncher.launch("cards_preview.html")
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("下載 HTML 預覽檔", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissExport) { Text("關閉") }
            }
        )
    }

    if (showImport) {
        var importReport by remember { mutableStateOf<String?>(null) }
        
        val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.use {
                        InputStreamReader(it).readText()
                    } ?: ""
                    
                    val obj = JSONObject(text)
                    val ansArr = obj.optJSONArray("answers") ?: JSONArray()
                    val ansList = mutableListOf<String>()
                    for (i in 0 until ansArr.length()) {
                        ansList.add(ansArr.getString(i))
                    }
                    
                    val qArr = obj.optJSONArray("questions") ?: JSONArray()
                    val qList = mutableListOf<Triple<String, String, String>>()
                    for (i in 0 until qArr.length()) {
                        val qObj = qArr.getJSONObject(i)
                        qList.add(Triple(qObj.optString("a", ""), qObj.optString("b", ""), qObj.optString("c", "")))
                    }
                    
                    onImportData(ansList, qList)
                    onDismissImport()
                } catch (e: Exception) {
                    Toast.makeText(context, "匯入失敗，格式錯誤", Toast.LENGTH_SHORT).show()
                }
            }
        }

        AlertDialog(
            onDismissRequest = onDismissImport,
            title = { Text("匯入卡牌", fontWeight = FontWeight.Bold) },
            text = { Text("請選擇先前匯出的 JSON 或 TXT 檔案。（若遇重複內容將自動略過）") },
            confirmButton = {
                Button(onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                }) { Text("選擇檔案") }
            },
            dismissButton = {
                TextButton(onClick = onDismissImport) { Text("取消") }
            }
        )
    }
}
