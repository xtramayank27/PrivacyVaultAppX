package com.privacyvault.app.ui.auth

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privacyvault.app.logic.CalculatorEngine
import com.privacyvault.app.ui.util.appViewModel
import com.privacyvault.app.ui.util.findActivity
import com.privacyvault.app.ui.util.vaultApp

private val BASIC_ROWS = listOf(
    listOf("AC", "⌫", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("( )", "0", ".", "=")
)

private val SCI_ROWS = listOf(
    listOf("sin", "cos", "tan", "ln", "log"),
    listOf("sin⁻¹", "cos⁻¹", "tan⁻¹", "√", "xʸ"),
    listOf("x²", "n!", "π", "e", "ans"),
    listOf("MC", "MR", "M+", "M−", "1/x")
)

private const val OPS = "+−×÷^"
private val TOKEN_AT_END = Regex("(asin\\(|acos\\(|atan\\(|sin\\(|cos\\(|tan\\(|log\\(|ln\\(|√\\(|ans)$")

/**
 * A full scientific calculator that doubles as the vault's disguise.
 * Typing the secret PIN (4–6 digits) and pressing "=" unlocks the vault (real PIN → real vault, decoy PIN → decoy vault).
 * Long-press "AC" opens the PIN-reset dialog. History and memory live in RAM only and vanish when the vault locks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalculatorScreen() {
    val ctx = LocalContext.current
    val container = ctx.vaultApp().container
    val activity = ctx.findActivity()
    val vm = appViewModel<AuthViewModel>()
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var expr by remember { mutableStateOf("") }
    var degrees by remember { mutableStateOf(true) }
    var sciOpen by remember { mutableStateOf(false) }
    var justEvaluated by remember { mutableStateOf(false) }
    var ans by remember { mutableDoubleStateOf(0.0) }
    var memory by remember { mutableDoubleStateOf(0.0) }
    var hasMemory by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    var lastExpr by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<Pair<String, String>>() }
    val showSci = sciOpen || landscape

    val hasOperators = expr.any { !it.isDigit() && it != '.' }
    val preview = remember(expr, degrees, ans) {
        if (hasOperators) CalculatorEngine.evaluate(expr, degrees, ans) else null
    }

    fun openCount() = expr.count { it == '(' }
    fun closeCount() = expr.count { it == ')' }
    fun beginIfEvaluated() {
        if (justEvaluated) {
            expr = ""
            lastExpr = ""
            justEvaluated = false
        }
    }

    fun append(token: String) {
        if (expr.length + token.length > 70) return
        beginIfEvaluated()
        expr += token
    }

    fun applyOperator(op: String) {
        justEvaluated = false
        if (expr.isEmpty()) {
            if (op == "−") expr = "−"
            return
        }
        val last = expr.last()
        expr = when {
            last == '(' -> if (op == "−") expr + op else expr
            last in OPS -> if (expr.length > 1) expr.dropLast(1) + op else expr
            else -> expr + op
        }
    }

    fun dot() {
        beginIfEvaluated()
        val run = expr.takeLastWhile { it.isDigit() || it == '.' }
        if (run.contains('.')) return
        expr += if (run.isEmpty()) "0." else "."
    }

    fun backspace() {
        if (justEvaluated) {
            expr = ""
            lastExpr = ""
            justEvaluated = false
            return
        }
        val m = TOKEN_AT_END.find(expr)
        expr = if (m != null) expr.dropLast(m.value.length) else expr.dropLast(1)
    }

    fun smartParen() {
        beginIfEvaluated()
        val last = expr.lastOrNull()
        val canClose = openCount() > closeCount() && last != null && (last.isDigit() || last == ')' || last == '!' || last == '%' || last == 'π' || last == 'e' || last == 's')
        if (canClose) {
            expr += ")"
        } else {
            val implicit = last != null && (last.isDigit() || last == ')' || last == 'π' || last == 'e' || last == '%')
            expr += if (implicit) "×(" else "("
        }
    }

    fun currentValue(): Double? = when {
        expr.isEmpty() -> null
        !hasOperators -> expr.toDoubleOrNull()
        else -> try { CalculatorEngine.evaluateDouble(expr, degrees, ans) } catch (e: Exception) { null }
    }

    fun onEquals() {
        if (expr.isEmpty()) return
        // Secret PIN entry
        if (expr.all { it.isDigit() } && expr.length in 4..6) {
            val r = vm.attempt(expr)
            if (r is AuthResult.Wrong && r.captureIntruder && activity != null) container.intruder.capture(activity)
            if (r !is AuthResult.Wrong) return
        }
        val v = try { CalculatorEngine.evaluateDouble(expr, degrees, ans) } catch (e: Exception) { null }
        if (v == null) {
            Toast.makeText(ctx, "Invalid expression", Toast.LENGTH_SHORT).show()
            return
        }
        val text = CalculatorEngine.format(v)
        history.add(expr to text)
        if (history.size > 60) history.removeAt(0)
        lastExpr = expr
        ans = v
        expr = text
        justEvaluated = true
    }

    fun key(label: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (label) {
            "AC" -> { expr = ""; lastExpr = ""; justEvaluated = false }
            "⌫" -> backspace()
            "=" -> onEquals()
            "." -> dot()
            "( )" -> smartParen()
            "+", "−", "×", "÷" -> applyOperator(label)
            "xʸ" -> applyOperator("^")
            "%" -> if (expr.isNotEmpty() && (expr.last().isDigit() || expr.last() == ')')) { justEvaluated = false; expr += "%" }
            "n!" -> if (expr.isNotEmpty() && (expr.last().isDigit() || expr.last() == ')')) { justEvaluated = false; expr += "!" }
            "x²" -> if (expr.isNotEmpty() && (expr.last().isDigit() || expr.last() == ')')) { justEvaluated = false; expr += "^2" }
            "1/x" -> {
                val v = currentValue()
                if (v != null && v != 0.0) {
                    lastExpr = "1/($expr)"
                    ans = 1.0 / v
                    expr = CalculatorEngine.format(ans)
                    justEvaluated = true
                }
            }
            "sin", "cos", "tan", "ln", "log" -> append("$label(")
            "sin⁻¹" -> append("asin(")
            "cos⁻¹" -> append("acos(")
            "tan⁻¹" -> append("atan(")
            "√" -> append("√(")
            "π", "e", "ans" -> append(label)
            "MC" -> { memory = 0.0; hasMemory = false }
            "MR" -> if (hasMemory) append(CalculatorEngine.format(memory).replace("E", "e"))
            "M+" -> currentValue()?.let { memory += it; hasMemory = true }
            "M−" -> currentValue()?.let { memory -= it; hasMemory = true }
            else -> append(label) // digits
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        // top bar: history · DEG/RAD · SCI · memory badge
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { showHistory = true }) { Icon(Icons.Filled.History, "History") }
            FilterChip(
                selected = degrees, onClick = { degrees = !degrees },
                label = { Text(if (degrees) "DEG" else "RAD") }
            )
            Box(Modifier.padding(start = 8.dp)) {
                if (!landscape) {
                    FilterChip(selected = sciOpen, onClick = { sciOpen = !sciOpen }, label = { Text("Scientific") })
                }
            }
            Box(Modifier.weight(1f))
            if (hasMemory) Text("M", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        }

        // display
        Column(
            Modifier.weight(if (showSci && !landscape) 0.7f else 1f).fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onLongClick = {
                        val text = if (justEvaluated) expr else (preview ?: expr)
                        if (text.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(text))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                        }
                    }
                ).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Bottom
        ) {
            Text(
                if (justEvaluated && lastExpr.isNotEmpty()) "$lastExpr =" else " ",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            val size = when {
                expr.length <= 8 -> 56.sp
                expr.length <= 12 -> 44.sp
                expr.length <= 20 -> 34.sp
                else -> 26.sp
            }
            Text(
                expr.ifEmpty { "0" }, fontSize = size, textAlign = TextAlign.End, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
            )
            Text(
                if (!justEvaluated && preview != null) "= $preview" else " ",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }

        // keys
        if (landscape) {
            Row(Modifier.weight(2.2f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyGrid(SCI_ROWS, Modifier.weight(5f), { k -> key(k) }) { if (it == "MR") { memory = 0.0; hasMemory = false } }
                KeyGrid(BASIC_ROWS, Modifier.weight(4f), { k -> key(k) }) { if (it == "AC") showReset = true }
            }
        } else {
            if (showSci) KeyGrid(SCI_ROWS, Modifier.weight(0.95f).fillMaxWidth(), { k -> key(k) }) { if (it == "MR") { memory = 0.0; hasMemory = false } }
            KeyGrid(BASIC_ROWS, Modifier.weight(if (showSci) 1.7f else 1.5f).fillMaxWidth(), { k -> key(k) }) { if (it == "AC") showReset = true }
        }
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("History") },
            text = {
                if (history.isEmpty()) {
                    Text("Your calculations will appear here.")
                } else {
                    LazyColumn {
                        items(history.reversed()) { (e, r) ->
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(onClick = {
                                        expr = r
                                        lastExpr = e
                                        justEvaluated = true
                                        showHistory = false
                                    }).padding(8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(e, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("= $r", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Close") } },
            dismissButton = { if (history.isNotEmpty()) TextButton(onClick = { history.clear() }) { Text("Clear") } }
        )
    }
    if (showReset) RecoveryDialog(vm) { showReset = false }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyGrid(
    rows: List<List<String>>,
    modifier: Modifier,
    onKey: (String) -> Unit,
    onLong: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label ->
                    val isDigit = label.length == 1 && label[0].isDigit() || label == "."
                    val isOp = label in listOf("+", "−", "×", "÷")
                    val isFunc = rows.size == 4
                    val bg: Color
                    val fg: Color
                    when {
                        label == "=" -> { bg = scheme.primary; fg = scheme.onPrimary }
                        isOp -> { bg = scheme.primaryContainer; fg = scheme.onPrimaryContainer }
                        label in listOf("AC", "⌫", "%", "( )") -> { bg = scheme.secondaryContainer; fg = scheme.onSecondaryContainer }
                        isFunc -> { bg = scheme.tertiaryContainer; fg = scheme.onTertiaryContainer }
                        else -> { bg = scheme.surfaceVariant; fg = scheme.onSurfaceVariant }
                    }
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(bg)
                            .combinedClickable(onClick = { onKey(label) }, onLongClick = { onLong(label) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, fontSize = if (isFunc) 17.sp else if (isDigit || isOp) 28.sp else 22.sp, color = fg, maxLines = 1)
                    }
                }
            }
        }
    }
}
