package com.example.presentation.tree

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import java.net.URLEncoder
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.tree.CodeRedemptionResult
import com.example.domain.tree.SpeciesGrowthProgress
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.presentation.MainViewModel
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.DashedGlassCard
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassHairlineTop
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhiteCta
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeCollectionScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRedeemDialog by remember { mutableStateOf(false) }
    var selectedTreeDetail by remember { mutableStateOf<TreeCatalogItem?>(null) }
    var rawInputCode by remember { mutableStateOf("") }
    var isRedeeming by remember { mutableStateOf(false) }
    var codeErrorMessage by remember { mutableStateOf<String?>(null) }
    var unlockedSuccessTree by remember { mutableStateOf<TreeCatalogItem?>(null) }

    val ownedTrees by viewModel.ownedTrees
    val activeTreeId by viewModel.activeTreeId
    val speciesGrowthMap by viewModel.speciesGrowthMap.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotionFlow.collectAsStateWithLifecycle()
    var collectionFilter by remember { mutableStateOf("ALL") } // ALL, UNLOCKED, LOCKED

    val context = LocalContext.current
    var inlineInputCode by remember { mutableStateOf("") }
    var inlineErrorMessage by remember { mutableStateOf<String?>(null) }
    var isInlineRedeeming by remember { mutableStateOf(false) }

    fun openWhatsApp(message: String) {
        try {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val url = "https://wa.me/918595520745?text=$encoded"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openInstagram() {
        try {
            val url = "https://www.instagram.com/lakshay_visuals/"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    EmeraldAmbientBackdrop(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tree_collection_screen"),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Tree Collection",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format("%d of %d unlocked", ownedTrees.size, TreeCatalog.ALL_TREES.size),
                                style = BadgeNumericStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EmeraldBright
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        BoxWithConstraints {
                            val isNarrowTopBar = maxWidth < 360.dp
                            if (isNarrowTopBar) {
                                IconButton(
                                    onClick = {
                                        rawInputCode = ""
                                        codeErrorMessage = null
                                        showRedeemDialog = true
                                    },
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .testTag("redeem_code_button")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = PureWhiteCta,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Key,
                                                contentDescription = "Redeem Code",
                                                tint = ObsidianInk,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        rawInputCode = ""
                                        codeErrorMessage = null
                                        showRedeemDialog = true
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PureWhiteCta,
                                        contentColor = ObsidianInk
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .testTag("redeem_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Redeem",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = ObsidianSurface.copy(alpha = 0.92f)
                    )
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                val activeCatalogTree = remember(activeTreeId) { TreeCatalog.findById(activeTreeId) }
                val activeSpeciesProgress = speciesGrowthMap[activeCatalogTree.id] ?: SpeciesGrowthProgress(treeId = activeCatalogTree.id)

                // Active Species Showcase Card (smooth AnimatedContent transition on selection!)
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    cornerRadius = 22.dp,
                    highlighted = true
                ) {
                    AnimatedContent(
                        targetState = activeCatalogTree to activeSpeciesProgress,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(260)) togetherWith fadeOut(animationSpec = tween(180))
                        },
                        label = "active_tree_showcase"
                    ) { (selectedTree, selectedProgress) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, selectedTree.palette.primaryFoliage.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            ) {
                                TreeArtworkCanvas(
                                    tree = selectedTree,
                                    stage = selectedProgress.stage,
                                    stageProgress = selectedProgress.stageProgress,
                                    modifier = Modifier.fillMaxSize(),
                                    isAnimated = !reducedMotion
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SELECTED FOR FOCUS & MY FOREST",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldBright
                                )
                                Text(
                                    text = selectedTree.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Stage ${selectedProgress.stage.stageNumber}/5 • ${selectedProgress.stage.displayName} (${selectedProgress.completedMinutes}m)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Filter Chips Row (All / Unlocked / Locked)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        "ALL" to "All (${TreeCatalog.ALL_TREES.size})",
                        "UNLOCKED" to "Unlocked (${ownedTrees.size})",
                        "LOCKED" to "Locked (${(TreeCatalog.ALL_TREES.size - ownedTrees.size).coerceAtLeast(0)})"
                    )
                    filters.forEach { (key, label) ->
                        val isFilterSelected = collectionFilter == key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFilterSelected) EmeraldBright else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { collectionFilter = key }
                                .testTag("collection_filter_${key.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isFilterSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isFilterSelected) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

            val displayedCatalogTrees = remember(collectionFilter, ownedTrees) {
                when (collectionFilter) {
                    "UNLOCKED" -> TreeCatalog.ALL_TREES.filter { ownedTrees.contains(it.id) }
                    "LOCKED" -> TreeCatalog.ALL_TREES.filter { !ownedTrees.contains(it.id) }
                    else -> TreeCatalog.ALL_TREES
                }
            }

            // Grid of Tree species - Adaptive Grid: 2 compact columns on mobile, 3+ on tablets
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("trees_grid")
            ) {
                items(displayedCatalogTrees, key = { it.id }) { tree ->
                    val isOwned = ownedTrees.contains(tree.id)
                    val isActive = activeTreeId == tree.id
                    val speciesProgress = speciesGrowthMap[tree.id] ?: SpeciesGrowthProgress(treeId = tree.id)

                    TreeCatalogCard(
                        tree = tree,
                        isOwned = isOwned,
                        isActive = isActive,
                        speciesProgress = speciesProgress,
                        reducedMotion = reducedMotion,
                        onSelect = {
                            if (isOwned) {
                                viewModel.selectActiveTree(tree.id)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Active tree set to ${tree.name}")
                                }
                            } else {
                                selectedTreeDetail = tree
                            }
                        },
                        onInfoClick = {
                            selectedTreeDetail = tree
                        }
                    )
                }

                // UNLOCK A TREE Section
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DashedGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("unlock_a_tree_section"),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Unlock a Tree",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Enter your secret code to unlock a premium tree species for your forest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))

                            OutlinedTextField(
                                value = inlineInputCode,
                                onValueChange = {
                                    inlineInputCode = it
                                    inlineErrorMessage = null
                                },
                                placeholder = { Text("Enter unlock code") },
                                singleLine = true,
                                isError = inlineErrorMessage != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("unlock_code_input")
                            )

                            if (inlineErrorMessage != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                ErrorStateBanner(message = inlineErrorMessage.orEmpty())
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    val codeToRedeem = inlineInputCode.trim()
                                    if (codeToRedeem.isNotBlank()) {
                                        isInlineRedeeming = true
                                        inlineErrorMessage = null
                                        viewModel.redeemUnlockCode(codeToRedeem) { result ->
                                            isInlineRedeeming = false
                                            when (result) {
                                                is CodeRedemptionResult.Success -> {
                                                    inlineInputCode = ""
                                                    val unlocked = TreeCatalog.findById(result.treeId)
                                                    unlockedSuccessTree = unlocked
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Success! ${unlocked.name} unlocked.")
                                                    }
                                                }
                                                is CodeRedemptionResult.Error -> {
                                                    inlineErrorMessage = result.message
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !isInlineRedeeming && inlineInputCode.isNotBlank(),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PureWhiteCta,
                                    contentColor = ObsidianInk
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("redeem_code_action_button")
                            ) {
                                if (isInlineRedeeming) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ObsidianInk,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = "Redeem Code",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // DON'T HAVE A CODE? Section
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dont_have_a_code_section"),
                        cornerRadius = 22.dp
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Need an Unlock Code?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Get exclusive access to VIP & Premium species",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Each special tree requires a unique pass code. Contact us directly to receive your code and unlock the species permanently in your forest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // GET CODE ON WHATSAPP Button
                            Button(
                                onClick = {
                                    openWhatsApp("Hi Lakshay, I want to unlock a tree in FoXus.")
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF25D366),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("get_code_whatsapp_button")
                            ) {
                                Text(
                                    text = "Get Code on WhatsApp",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // GET CODE ON INSTAGRAM Button
                            OutlinedButton(
                                onClick = {
                                    openInstagram()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color(0xFFE1306C)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("get_code_instagram_button")
                            ) {
                                Text(
                                    text = "Get Code on Instagram",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE1306C),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Code Redemption Dialog
    if (showRedeemDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isRedeeming) showRedeemDialog = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Redeem Tree Code",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter your secret unlock code to add a premium tree species to your collection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = rawInputCode,
                        onValueChange = {
                            rawInputCode = it
                            codeErrorMessage = null
                        },
                        label = { Text("Unlock Code") },
                        placeholder = { Text("e.g. SAKU-7F3K-92MX") },
                        singleLine = true,
                        isError = codeErrorMessage != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_input_field"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (codeErrorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ErrorStateBanner(message = codeErrorMessage.orEmpty())
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tip: Codes look like SAKU-XXXX-XXXX, GOLD-XXXX-XXXX, etc.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isRedeeming = true
                        codeErrorMessage = null
                        viewModel.redeemUnlockCode(rawInputCode) { result ->
                            isRedeeming = false
                            when (result) {
                                is CodeRedemptionResult.Success -> {
                                    showRedeemDialog = false
                                    unlockedSuccessTree = TreeCatalog.findById(result.treeId)
                                }
                                is CodeRedemptionResult.Error -> {
                                    codeErrorMessage = result.message
                                }
                            }
                        }
                    },
                    enabled = !isRedeeming && rawInputCode.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_redeem_button")
                ) {
                    if (isRedeeming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Redeem", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showRedeemDialog = false },
                    enabled = !isRedeeming,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Success Unlocked Celebration Dialog
    unlockedSuccessTree?.let { tree ->
        AlertDialog(
            onDismissRequest = { unlockedSuccessTree = null },
            icon = null,
            title = null,
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = tree.palette.primaryFoliage.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        TreeArtworkCanvas(
                            tree = tree,
                            modifier = Modifier.fillMaxSize(),
                            isAnimated = true
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "${tree.name} Unlocked!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = tree.poeticDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Set as active tree now?",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.selectActiveTree(tree.id)
                        unlockedSuccessTree = null
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("${tree.name} is now your active tree!")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tree.palette.primaryFoliage
                    )
                ) {
                    Text("Set as Active", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { unlockedSuccessTree = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Done")
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Tree Detail / Unlock Info Dialog
    selectedTreeDetail?.let { tree ->
        val isOwned = ownedTrees.contains(tree.id)
        val isActive = activeTreeId == tree.id
        val isVip = tree.id == "tree_love"
        val isPeacock = tree.id == "tree_peacock"
        val isPremium = !isVip && !isPeacock && tree.id != TreeCatalog.DEFAULT_TREE_ID
        val detailProgress = speciesGrowthMap[tree.id] ?: SpeciesGrowthProgress(treeId = tree.id)
        var inspectedStage by remember(tree.id, isOwned, detailProgress.stage) {
            mutableStateOf(if (isOwned) detailProgress.stage else TreeGrowthStage.MATURE)
        }

        AlertDialog(
            onDismissRequest = { selectedTreeDetail = null },
            title = null,
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Tree Hero Artwork
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                color = tree.palette.primaryFoliage.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        TreeArtworkCanvas(
                            tree = tree,
                            stage = inspectedStage,
                            stageProgress = if (inspectedStage == detailProgress.stage && isOwned) detailProgress.stageProgress else 1f,
                            modifier = Modifier.fillMaxSize(),
                            isAnimated = true
                        )

                        // Top Badges Overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when {
                                isPeacock -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF0A6B78)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFFFD86B),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "2H MARATHON",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFFFD86B)
                                            )
                                        }
                                    }
                                }
                                isVip -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFE91E63)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "VIP SPECIES",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                isPremium -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF2E7D32).copy(alpha = 0.95f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFFFD54F),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "PREMIUM",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "STARTER",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (isActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "CURRENTLY ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = tree.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = tree.titleDescription,
                        style = MaterialTheme.typography.labelMedium,
                        color = tree.palette.primaryFoliage,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = tree.poeticDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Interactive 5-Stage Growth Inspector Strip
                    Text(
                        text = if (isOwned) {
                            "Stage ${detailProgress.stage.stageNumber}/5: ${detailProgress.stage.displayName} • ${detailProgress.completedMinutes}m focused"
                        } else {
                            "Preview Growth Stages (${inspectedStage.displayName})"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldBright,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TreeGrowthStage.entries.forEach { stageItem ->
                            val reached = !isOwned || detailProgress.stage.stageNumber >= stageItem.stageNumber
                            val selected = inspectedStage == stageItem
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    selected -> EmeraldBright
                                    reached -> tree.palette.primaryFoliage.copy(alpha = 0.25f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { inspectedStage = stageItem }
                            ) {
                                Text(
                                    text = stageItem.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!isOwned) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isPeacock) {
                                        "Complete a 2-hour (120m) focus session to auto-unlock, or redeem royal code"
                                    } else {
                                        "Requires an unlock code"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Tree-Specific WhatsApp Purchase / Unlock Button
                        Button(
                            onClick = {
                                openWhatsApp("Hi Lakshay, I want to unlock the ${tree.name} in FoXus.")
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF25D366),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("unlock_tree_whatsapp_button")
                        ) {
                            Text(
                                text = "UNLOCK ${tree.name.uppercase()} ON WHATSAPP",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Instagram Button
                        OutlinedButton(
                            onClick = {
                                openInstagram()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFE1306C)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("get_code_instagram_button_detail")
                        ) {
                            Text(
                                text = "GET CODE ON INSTAGRAM",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE1306C),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (isOwned) {
                    Button(
                        onClick = {
                            viewModel.selectActiveTree(tree.id)
                            selectedTreeDetail = null
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("${tree.name} set as active tree")
                            }
                        },
                        enabled = !isActive,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isActive) "Currently Active" else "Select Tree", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            selectedTreeDetail = null
                            rawInputCode = ""
                            codeErrorMessage = null
                            showRedeemDialog = true
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Enter Code", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { selectedTreeDetail = null },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Close")
                }
            },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
internal fun TreeCatalogCard(
    tree: TreeCatalogItem,
    isOwned: Boolean,
    isActive: Boolean,
    onSelect: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    speciesProgress: SpeciesGrowthProgress = SpeciesGrowthProgress(treeId = tree.id),
    reducedMotion: Boolean = false
) {
    val animatedBorderColor by animateColorAsState(
        targetValue = when {
            isActive -> EmeraldBright
            isOwned -> GlassHairlineTop
            else -> Color.White.copy(alpha = 0.08f)
        },
        animationSpec = tween(durationMillis = 280),
        label = "card_border_${tree.id}"
    )
    val animatedCardScale by animateFloatAsState(
        targetValue = if (isActive) 1.015f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_scale_${tree.id}"
    )

    val isVip = tree.id == "tree_love"
    val isPeacock = tree.id == "tree_peacock"
    val isPremium = !isVip && !isPeacock && tree.id != TreeCatalog.DEFAULT_TREE_ID

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(animatedCardScale)
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = animatedBorderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable { onSelect() }
            .testTag("tree_card_${tree.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val cardWidth = maxWidth
            val isUltraCompact = cardWidth < 150.dp
            val horizontalCardPadding = if (isUltraCompact) 8.dp else 12.dp
            val artworkHeight = if (cardWidth < 140.dp) 95.dp else if (cardWidth > 200.dp) 140.dp else 115.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalCardPadding, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Badge Bar: Tier (VIP/PREMIUM) + Info click affordance
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        isPeacock -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF0A6B78),
                                modifier = Modifier.testTag("peacock_badge_${tree.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD86B),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "2H MARATHON",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFFD86B),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        isVip -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFE91E63),
                                modifier = Modifier.testTag("vip_badge_${tree.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "VIP",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        isPremium -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF2E7D32).copy(alpha = 0.9f),
                                modifier = Modifier.testTag("premium_badge_${tree.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD54F),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "PREMIUM",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "STARTER",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Info pill
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onInfoClick() }
                            .testTag("tree_info_${tree.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "i",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Species Visual Showcase (Actual Species Artwork Canvas)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(artworkHeight)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = tree.palette.primaryFoliage.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(16.dp)
                        )
                ) {
                    TreeArtworkCanvas(
                        tree = tree,
                        stage = if (isOwned) speciesProgress.stage else TreeGrowthStage.MATURE,
                        stageProgress = if (isOwned) speciesProgress.stageProgress else 1f,
                        modifier = Modifier.fillMaxSize(),
                        isAnimated = isActive && !reducedMotion
                    )

                    // If locked, overlay subtle dark veil with lock glyph while keeping artwork clearly visible
                    if (!isOwned) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x730A120E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xDD121B16),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked species",
                                        tint = Color(0xFFEEEEEE),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Tree Title
                Text(
                    text = tree.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                // Short Description (always shown on every species card)
                Text(
                    text = tree.titleDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Current Growth Stage + Relevant Focus Progress
                if (isOwned) {
                    val targetMinutesLabel = speciesProgress.nextStage?.let {
                        "${speciesProgress.completedMinutes}/${it.requiredMinutes}m"
                    } ?: "${speciesProgress.completedMinutes}m • Max"
                    Text(
                        text = "Stage ${speciesProgress.stage.stageNumber}/5 • ${speciesProgress.stage.displayName} ($targetMinutesLabel)",
                        style = MaterialTheme.typography.labelSmall,
                        color = tree.palette.foliageHighlight,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { speciesProgress.overallProgress.coerceAtLeast(0.06f) },
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = tree.palette.foliageHighlight,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                } else {
                    Text(
                        text = "Stage 1 Seed • Secret Code Unlock",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9EA8A2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Status Pill
                when {
                    isActive -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    isOwned -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Locked",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
