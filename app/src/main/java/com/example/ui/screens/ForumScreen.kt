package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.model.DiagnosisOutput
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.ui.viewmodel.UiDataState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ForumScreen(
    currentUserId: String,
    postsState: UiDataState<List<ForumPost>>,
    selectedPostReplies: List<ForumReply>,
    prefillDiagnosis: DiagnosisOutput?,
    onClearPrefill: () -> Unit,
    onSelectPost: (String?) -> Unit,
    onCreatePost: (crop: String, title: String, question: String, diseaseGuess: String) -> Unit,
    onAddReply: (postId: String, isExpertRole: Boolean, body: String) -> Unit,
    onDeletePost: (String) -> Unit
) {
    var statusFilter by remember { mutableStateOf("SEMUA") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeDetailPost by remember { mutableStateOf<ForumPost?>(null) }

    LaunchedEffect(prefillDiagnosis) {
        if (prefillDiagnosis != null) {
            showCreateDialog = true
        }
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID")) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("create_forum_post_fab")
            ) {
                Icon(Icons.Default.AddComment, contentDescription = "Tanya Ahli Agronomi")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Forum Konsultasi Ahli",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Tanya jawab sesama petani & pakar agronomi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "SEMUA" to "Semua Diskusi",
                        "OPEN" to "Menunggu Jawaban",
                        "ANSWERED" to "Terjawab"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = statusFilter == key,
                            onClick = { statusFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            when (postsState) {
                is UiDataState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiDataState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Text(
                                text = postsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiDataState.Success -> {
                    val filtered = postsState.data.filter { post ->
                        statusFilter == "SEMUA" || post.status == statusFilter
                    }
                    if (filtered.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Forum,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text("Belum ada diskusi konsultasi", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Jika hasil deteksi AI dirasa kurang meyakinkan, kirim pertanyaan untuk mendapat saran dari pakar agronomi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Buat Pertanyaan Pertama")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { post ->
                            ForumPostCard(
                                post = post,
                                isAuthor = post.authorId == currentUserId,
                                dateFmt = dateFmt,
                                onOpen = {
                                    onSelectPost(post.id)
                                    activeDetailPost = post
                                },
                                onDelete = { onDeletePost(post.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreateDialog) {
        CreateForumPostDialog(
            prefill = prefillDiagnosis,
            onSubmit = { crop, title, question, guess ->
                onCreatePost(crop, title, question, guess)
                onClearPrefill()
                showCreateDialog = false
            },
            onDismiss = {
                onClearPrefill()
                showCreateDialog = false
            }
        )
    }

    activeDetailPost?.let { post ->
        ForumPostDetailDialog(
            post = post,
            replies = selectedPostReplies,
            dateFmt = dateFmt,
            onSendReply = { isExpert, body ->
                onAddReply(post.id, isExpert, body)
            },
            onDismiss = {
                onSelectPost(null)
                activeDetailPost = null
            }
        )
    }
}

@Composable
private fun ForumPostCard(
    post: ForumPost,
    isAuthor: Boolean,
    dateFmt: SimpleDateFormat,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val isAnswered = post.status == "ANSWERED"
    val timeLabel = remember(post.createdAt) {
        dateFmt.format(post.createdAt?.toDate() ?: Date())
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = post.cropName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = if (isAnswered) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isAnswered) "Terjawab (${post.replyCount})" else "Menunggu Jawaban",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isAnswered) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (isAuthor) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus diskusi",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(post.question, style = MaterialTheme.typography.bodySmall, maxLines = 3)

            if (post.diseaseGuess.isNotBlank()) {
                Text(
                    text = "Dugaan awal AI: ${post.diseaseGuess}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${post.authorName} • ${post.locationName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CreateForumPostDialog(
    prefill: DiagnosisOutput?,
    onSubmit: (crop: String, title: String, question: String, guess: String) -> Unit,
    onDismiss: () -> Unit
) {
    var crop by remember(prefill) {
        mutableStateOf(prefill?.cropName ?: PlantCatalogRepository.supportedCrops.first().name)
    }
    var title by remember(prefill) {
        mutableStateOf(
            if (prefill != null) "Konfirmasi gejala ${prefill.diseaseName} pada ${prefill.cropName}" else ""
        )
    }
    var guess by remember(prefill) {
        mutableStateOf(prefill?.let { "${it.diseaseName} (${it.confidencePercent}%)" } ?: "")
    }
    var question by remember(prefill) {
        mutableStateOf(
            if (prefill != null) {
                "Hasil pindai AI mendeteksi ${prefill.diseaseName} (${prefill.confidencePercent}%). Gejala: ${prefill.summary}. Apakah penanganan paling aman saat ini?"
            } else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konsultasi ke Ahli Agronomi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlantCatalogRepository.supportedCrops.forEach { item ->
                        FilterChip(
                            selected = crop == item.name,
                            onClick = { crop = item.name },
                            label = { Text(item.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Pertanyaan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guess,
                    onValueChange = { guess = it },
                    label = { Text("Dugaan Penyakit / Skor AI (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Ceritakan gejala daun, cuaca & kondisi lahan") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(crop, title, question, guess) },
                enabled = title.trim().length >= 3 && question.trim().length >= 5
            ) {
                Text("Kirim")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ForumPostDetailDialog(
    post: ForumPost,
    replies: List<ForumReply>,
    dateFmt: SimpleDateFormat,
    onSendReply: (isExpertRole: Boolean, body: String) -> Unit,
    onDismiss: () -> Unit
) {
    var replyText by remember { mutableStateOf("") }
    var isExpertRole by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(post.title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(post.question, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "Oleh ${post.authorName} • ${post.locationName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Text("Diskusi & Tanggapan (${replies.size})", style = MaterialTheme.typography.titleSmall)

                LazyColumn(
                    modifier = Modifier.height(190.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (replies.isEmpty()) {
                        item {
                            Text(
                                text = "Belum ada balasan. Jadilah yang pertama memberi saran penanganan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(replies, key = { it.id }) { reply ->
                            val expert = reply.authorRole == "PAKAR_AGRONOMI"
                            Surface(
                                color = if (expert) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (expert) {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "${reply.authorName} • ${if (expert) "Pakar Agronomi" else "Petani"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(reply.body, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = dateFmt.format(reply.createdAt?.toDate() ?: Date()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !isExpertRole,
                        onClick = { isExpertRole = false },
                        label = { Text("Petani") }
                    )
                    FilterChip(
                        selected = isExpertRole,
                        onClick = { isExpertRole = true },
                        label = { Text("Pakar Agronomi") }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Tulis saran penanganan...") },
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (replyText.trim().length >= 2) {
                                onSendReply(isExpertRole, replyText)
                                replyText = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Kirim balasan",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
