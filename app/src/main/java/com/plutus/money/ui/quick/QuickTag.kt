package com.plutus.money.ui.quick

import com.plutus.money.ui.Motion
import androidx.compose.runtime.rememberCoroutineScope
import com.plutus.money.domain.Candidate
import android.content.Intent
import androidx.compose.foundation.layout.Row
import com.plutus.money.MainActivity
import com.plutus.money.ui.PendingNav

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.plutus.money.AppGraph
import com.plutus.money.data.CategoryKind
import com.plutus.money.data.Transaction
import com.plutus.money.domain.Direction
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.formatTime
import com.plutus.money.ui.theme.PlutusTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Bottom sheet drawn as an overlay window over whatever app is open, asking what a just-captured BCA payment was.
 * An overlay rather than an activity: MIUI blocks background activity starts behind a separate toggle, overlays only need "Display over other apps".
 */
object QuickTag {
    private val main = Handler(Looper.getMainLooper())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var current: Pair<WindowManager, FrameLayout>? = null

    fun canShow(ctx: Context) = Settings.canDrawOverlays(ctx)

    fun show(ctx: Context, txnId: Long) {
        if (!canShow(ctx)) return
        main.post { open(ctx.applicationContext, txnId) }
    }

    private fun open(ctx: Context, txnId: Long) {
        close()
        val wm = ctx.getSystemService(WindowManager::class.java)
        val owner = OverlayOwner()
        var dismiss: () -> Unit = {}
        val root = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) { dismiss(); return true }
                return super.dispatchKeyEvent(event)
            }
        }
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        root.addView(ComposeView(ctx).apply {
            setContent {
                var visible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { visible = true }
                fun hideThen(action: () -> Unit) { visible = false; main.postDelayed({ action(); close() }, 220) }
                dismiss = { hideThen {} }
                PlutusTheme {
                    QuickTagOverlay(
                        txnId, visible,
                        onPick = { t, categoryId, note -> hideThen { save(t, categoryId, note) } },
                        onLater = { t, note -> hideThen { save(t, null, note) } },
                        onSplit = { t, note ->
                            hideThen {
                                save(t, null, note)
                                ctx.startActivity(
                                    Intent(ctx, MainActivity::class.java).putExtra(PendingNav.EXTRA, "split/${t.id}")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                                )
                            }
                        },
                        onDismiss = { hideThen {} },
                    )
                }
            }
        })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT,
        ).apply {
            dimAmount = 0.35f
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        runCatching { wm.addView(root, lp) }.onSuccess { current = wm to root }
    }

    private fun close() {
        current?.let { (wm, v) -> runCatching { wm.removeView(v) } }
        current = null
    }

    private fun save(t: Transaction, categoryId: Long?, note: String) = io.launch {
        if (categoryId != null && categoryId != t.categoryId) AppGraph.ingestor.setCategory(t.id, categoryId)
        val cleaned = note.trim().ifBlank { null }
        if (cleaned != t.note) AppGraph.dao.transaction(t.id)?.let { AppGraph.dao.update(it.copy(note = cleaned)) }
        AppGraph.dao.markChecked(listOf(t.id)) // answered: picked, kept as is, or split. Dismissing leaves it waiting.
    }
}

private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }
}

private fun appName(pkg: String?) = when (pkg) {
    "com.bca" -> "BCA mobile"
    "com.bca.mybca.omni.android" -> "myBCA"
    else -> "BCA"
}

@Composable
private fun QuickTagOverlay(
    txnId: Long,
    visible: Boolean,
    onPick: (Transaction, Long, String) -> Unit,
    onLater: (Transaction, String) -> Unit,
    onSplit: (Transaction, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val txn by produceState<Transaction?>(null, txnId) { value = AppGraph.dao.transaction(txnId) }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss))
        AnimatedVisibility(
            visible = visible && txn != null,
            enter = slideInVertically(Motion.ease()) { it } + fadeIn(Motion.ease()),
            exit = slideOutVertically(Motion.ease(Motion.SHORT)) { it } + fadeOut(Motion.ease(Motion.SHORT)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            // An overlay has no Activity surface providing content color, so set it here.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                txn?.let { SheetContent(it, onPick, onLater, onSplit) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetContent(t: Transaction, onPick: (Transaction, Long, String) -> Unit, onLater: (Transaction, String) -> Unit, onSplit: (Transaction, String) -> Unit) {
    val categories by remember { AppGraph.dao.categories() }.collectAsState(emptyList())
    var note by remember(t.id) { mutableStateOf("") }
    val out = t.direction == Direction.OUT
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
        Spacer(Modifier.height(14.dp))
        Text(
            "${if (out) "Money out" else "Money in"} · ${appName(t.sourceApp)} · ${formatTime(t.occurredAt)}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Text(
            (if (out) "-" else "+") + formatAmount(t.amount),
            style = MaterialTheme.typography.displayMedium,
            color = if (out) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        val bill by produceState<String?>(null, t.id) { value = AppGraph.dao.billSettledBy(t.id) }
        bill?.let {
            Text("✓ $it bill marked paid", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        if (!out) {
            var settled by remember(t.id) { mutableStateOf<String?>(null) }
            var candidates by remember(t.id) { mutableStateOf(emptyList<Candidate>()) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(t.id) {
                val done = AppGraph.dao.sharesSettledBy(t.id)
                settled = done.firstOrNull()?.friend
                if (done.isEmpty()) candidates = AppGraph.ingestor.repaymentCandidates(t.id)
            }
            settled?.let {
                Text("✓ $it paid you back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            if (settled == null && candidates.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(if (candidates.size == 1) "Is this ${candidates[0].friend} paying you back?" else "Is this a friend paying you back?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidates.forEach { c ->
                        Text(
                            "Yes, ${c.friend}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                .clickable { scope.launch { AppGraph.ingestor.settleRepaymentManually(t.id, c.shareIds); settled = c.friend } }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
        t.bankCategory?.let {
            Text("BCA says: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        Text("What was it?", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = 4, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val options = categories.filter { it.kind == if (out) CategoryKind.EXPENSE else CategoryKind.INCOME }
            options.forEach { c ->
                val selected = c.id == t.categoryId
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .then(if (selected) Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh) else Modifier)
                        .clickable { onPick(t, c.id, note) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(if (selected) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), CircleShape).padding(3.dp) else Modifier.padding(3.dp)) {
                        CategoryBadge(c.icon, size = 44)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(c.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat((4 - options.size % 4) % 4) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = note, onValueChange = { note = it.take(80) },
            placeholder = { Text("Add a note (optional)") },
            singleLine = true, shape = CircleShape, modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedBorderColor = Color.Transparent,
            ),
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            if (t.direction == Direction.OUT) TextButton(onClick = { onSplit(t, note) }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Split bill", style = MaterialTheme.typography.bodyLarge)
            }
            TextButton(onClick = { onLater(t, note) }, modifier = Modifier.weight(1f).height(48.dp)) {
                Text(if (t.categoryId != null) "Keep as is" else "Later", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
