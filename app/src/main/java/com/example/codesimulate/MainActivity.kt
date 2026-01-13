package com.example.codesimulate

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.exoplayer.offline.Download
import com.example.codesimulate.ui.theme.CODESIMULATETheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PuzzleSolverScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PuzzleSolverScreen() {
    var selectedAlgorithm by remember { mutableStateOf("BFS") }
    var bfsSteps by remember { mutableStateOf<List<SearchNode>>(emptyList()) }
    var dfsSteps by remember { mutableStateOf<List<SearchNode>>(emptyList()) }
    var currentSteps by remember { mutableStateOf<List<SearchNode>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val startState = arrayOf(
        intArrayOf(7, 2, 4),
        intArrayOf(5, 0, 6),
        intArrayOf(8, 3, 1)
    )

    val goalState = arrayOf(
        intArrayOf(0, 1, 2),
        intArrayOf(3, 4, 5),
        intArrayOf(6, 7, 8)
    )

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showExportDialog = true
        } else {
            Toast.makeText(context, "Cần quyền truy cập lưu trữ để xuất PDF", Toast.LENGTH_SHORT).show()
        }
    }

    // Chạy thuật toán
    fun runAlgorithms() {
        isLoading = true
        errorMessage = null

        scope.launch {
            try {
                val (bfsResult, dfsResult) = withContext(Dispatchers.Default) {
                    val solver = PuzzleSolver(startState, goalState)
                    val bfs = solver.solveBFS()
                    val dfs = solver.solveDFS()
                    Pair(bfs, dfs)
                }
                bfsSteps = bfsResult
                dfsSteps = dfsResult
                currentSteps = if (selectedAlgorithm == "BFS") bfsResult else dfsResult
                errorMessage = null
            } catch (e: Exception) {
                errorMessage = "Lỗi: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    // Xuất PDF
    fun exportPdf() {
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val exporter = PdfExporter(context)
                    exporter.exportToPdf(bfsSteps, dfsSteps, startState, goalState)
                }

                if (file != null) {
                    Toast.makeText(context, "PDF đã được lưu: ${file.name}", Toast.LENGTH_LONG).show()

                    // Mở PDF
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/pdf")
                        flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    }
                    context.startActivity(intent)
                } else {
                    Toast.makeText(context, "Lỗi khi tạo PDF", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
                e.printStackTrace()
            }
        }
    }

    LaunchedEffect(Unit) {
        runAlgorithms()
    }

    LaunchedEffect(selectedAlgorithm) {
        currentSteps = if (selectedAlgorithm == "BFS") bfsSteps else dfsSteps
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "8-Puzzle Solver - $selectedAlgorithm",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    // Nút xuất PDF
                    IconButton(
                        onClick = {
                            if (bfsSteps.isNotEmpty() && dfsSteps.isNotEmpty()) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    // Android 10+ không cần permission
                                    showExportDialog = true
                                } else {
                                    // Android 9 trở xuống cần permission
                                    if (ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        showExportDialog = true
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    }
                                }
                            } else {
                                Toast.makeText(context, "Vui lòng đợi thuật toán chạy xong", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = bfsSteps.isNotEmpty() && dfsSteps.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Xuất PDF"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Algorithm selection buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { selectedAlgorithm = "BFS" },
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedAlgorithm == "BFS")
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("BFS", fontWeight = FontWeight.Bold)
                        if (bfsSteps.isNotEmpty()) {
                            Text("${bfsSteps.size} bước", fontSize = 10.sp)
                        }
                    }
                }

                Button(
                    onClick = { selectedAlgorithm = "DFS" },
                    modifier = Modifier.weight(1f),
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedAlgorithm == "DFS")
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("DFS", fontWeight = FontWeight.Bold)
                        if (dfsSteps.isNotEmpty()) {
                            Text("${dfsSteps.size} bước", fontSize = 10.sp)
                        }
                    }
                }
            }

            // Initial and Goal states
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Ma trận A (Khởi tạo)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        PuzzleGrid(startState, showLabel = true, gridLabel = "A")
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Ma trận B (Đích)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        PuzzleGrid(goalState, isGoal = true, showLabel = true, gridLabel = "B")
                    }
                }
            }

            // Error message
            if (errorMessage != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Results header
            Row(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bảng tìm kiếm",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Đang tính...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (currentSteps.isNotEmpty()) {
                    Text(
                        text = "${currentSteps.size} bước",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }

            // Results table
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Đang tìm kiếm lời giải...")
                    }
                }
            } else if (currentSteps.isNotEmpty()) {
                SearchResultTable(currentSteps)
            }
        }
    }

    // Dialog xác nhận xuất PDF
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Xuất PDF") },
            text = {
                Column {
                    Text("Xuất kết quả BFS và DFS ra file PDF?")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "• BFS: ${bfsSteps.size} bước",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    Text(
                        "• DFS: ${dfsSteps.size} bước",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        exportPdf()
                    }
                ) {
                    Text("Xuất PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
fun PuzzleGrid(
    state: Array<IntArray>,
    label: String = "",
    showLabel: Boolean = false,
    gridLabel: String = "",
    isGoal: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            modifier = Modifier
                .border(
                    width = 2.dp,
                    color = if (isGoal) Color(0xFF4CAF50) else Color(0xFF2196F3),
                    shape = RoundedCornerShape(4.dp)
                )
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
        ) {
            for (row in state) {
                Row {
                    for (cell in row) {
                        Box(
                            modifier = Modifier
                                .size(35.dp)
                                .border(0.5.dp, Color.Gray)
                                .background(
                                    when {
                                        cell == 0 -> Color(0xFFEEEEEE)
                                        isGoal -> Color(0xFFE8F5E9)
                                        else -> Color.White
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cell != 0) {
                                Text(
                                    text = cell.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isGoal) Color(0xFF2E7D32) else Color(0xFF1565C0)
                                )
                            }
                        }
                    }
                }
            }
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        if (showLabel && gridLabel.isNotEmpty()) {
            Text(
                text = gridLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
                color = if (isGoal) Color(0xFF4CAF50) else Color(0xFF2196F3)
            )
        }
    }
}

@Composable
fun SearchResultTable(steps: List<SearchNode>) {
    Card(
        modifier = Modifier.fillMaxSize(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .background(Color(0xFF1976D2))
                    .padding(8.dp)
            ) {
                TableHeaderCell("Bước", 70.dp)
                TableHeaderCell("u", 70.dp)
                TableHeaderCell("Định kề với u và chưa đánh dấu", 450.dp)
                TableHeaderCell("L (Open List)", 200.dp)
                TableHeaderCell("Father", 200.dp)
            }

            // Data rows
            LazyColumn {
                itemsIndexed(steps) { index, node ->
                    Row(
                        modifier = Modifier
                            .background(
                                if (index % 2 == 0) Color.White else Color(0xFFF5F5F5)
                            )
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.width(70.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = node.step.toString(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Box(
                            modifier = Modifier.width(70.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (node.label.isNotEmpty()) {
                                Text(
                                    text = node.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1976D2)
                                )
                            } else {
                                Text(
                                    text = "Khởi tạo",
                                    fontSize = 10.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                )
                            }
                        }

                        Box(modifier = Modifier.width(450.dp)) {
                            if (node.children.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    node.children.forEach { child ->
                                        PuzzleGrid(
                                            state = child.state,
                                            label = child.label
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = if (node.step == 0) "Trạng thái ban đầu" else "Không có",
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp),
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    color = Color.Gray
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(200.dp)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = node.openList.joinToString(", "),
                                fontSize = 11.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(200.dp)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = node.fatherInfo.ifEmpty { "-" },
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    Divider(color = Color.LightGray, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
    }
}