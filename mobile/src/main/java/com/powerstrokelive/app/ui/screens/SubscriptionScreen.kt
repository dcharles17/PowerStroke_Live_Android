package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.billingclient.api.ProductDetails
import com.powerstrokelive.app.billing.BillingRepository
import com.powerstrokelive.app.ui.components.ProFeatureItem
import kotlinx.coroutines.launch

/**
 * Subscription Screen
 *
 * Shows:
 * - Current subscription status
 * - Feature list (Alerts, Trip Logging, Layouts, Profiles)
 * - Monthly vs Yearly pricing cards
 * - Purchase buttons
 * - Restore purchases button
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    isPro: Boolean,
    products: List<ProductDetails>,
    onPurchaseClick: (ProductDetails) -> Unit,
    onRestorePurchases: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Subscription") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Current Status
            if (isPro) {
                ProSubscriptionStatus()
            } else {
                FreeSubscriptionStatus()
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Feature List
            ProFeaturesList()

            Spacer(modifier = Modifier.height(32.dp))

            // Pricing Cards (only show if not subscribed)
            if (!isPro) {
                PricingCards(
                    products = products,
                    onPurchaseClick = onPurchaseClick
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Restore Purchases Button
                TextButton(onClick = onRestorePurchases) {
                    Text("Restore Purchases")
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Terms and Privacy
                Text(
                    text = "Subscriptions auto-renew unless canceled. See Terms & Privacy for details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
        }
    }
}

@Composable
private fun ProSubscriptionStatus() {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "Pro Subscription Active",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "All features unlocked",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FreeSubscriptionStatus() {
    Text(
        text = "Unlock Pro Features",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Get advanced monitoring and customization",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ProFeaturesList() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "What's Included:",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        ProFeatureItem(
            title = "Temperature Alerts",
            description = "Custom threshold alerts with local notifications for all temperature sensors"
        )
        ProFeatureItem(
            title = "Trip Logging",
            description = "Record driving sessions with telemetry snapshots and export as JSON"
        )
        ProFeatureItem(
            title = "Custom Dashboard Layouts",
            description = "Create unlimited custom layouts with any combination of 50+ sensors"
        )
        ProFeatureItem(
            title = "Multi-Vehicle Profiles",
            description = "Save different configurations for multiple vehicles with per-vehicle settings"
        )
    }
}

@Composable
private fun PricingCards(
    products: List<ProductDetails>,
    onPurchaseClick: (ProductDetails) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Choose Your Plan:",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        products.forEach { product ->
            PricingCard(
                product = product,
                onClick = { onPurchaseClick(product) }
            )
        }
    }
}

@Composable
private fun PricingCard(
    product: ProductDetails,
    onClick: () -> Unit
) {
    val isYearly = product.productId.contains("yearly")
    val offerDetails = product.subscriptionOfferDetails?.firstOrNull()
    val pricingPhase = offerDetails?.pricingPhases?.pricingPhaseList?.firstOrNull()
    val price = pricingPhase?.formattedPrice ?: "N/A"

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isYearly) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isYearly) "Yearly" else "Monthly",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (isYearly) {
                        Text(
                            text = "Save 33%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = price,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (isYearly) "$price per year" else "$price per month",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Helper composable for Pro feature list items (shared between screens)
 */
@Composable
fun ProFeatureItem(title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
