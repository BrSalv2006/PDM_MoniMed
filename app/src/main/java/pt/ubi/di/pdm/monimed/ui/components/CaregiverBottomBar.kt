package pt.ubi.di.pdm.monimed.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.ui.theme.MoniMedTheme

/**
 * Navigation tabs for the caregiver bottom bar.
 */
enum class CaregiverTab(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector
) {
    HOME(R.string.tab_home, Icons.Default.Home),
    PATIENTS(R.string.tab_patients, Icons.Default.Group),
    MEDICATIONS(R.string.tab_medications, Icons.Default.Medication),
    APPOINTMENTS(R.string.tab_appointments, Icons.Default.CalendarMonth),
    BLOOD_PRESSURE(R.string.tab_blood_pressure, Icons.Default.Favorite)
}

/**
 * Caregiver bottom navigation bar.
 */
@Composable
fun CaregiverBottomNavigationBar(
    selectedTab: CaregiverTab,
    onTabSelected: (CaregiverTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = moniMedNavigationBarInsets
    ) {
        CaregiverTab.entries.forEach { tab ->
            val isSelected = selectedTab == tab
            val label = stringResource(tab.labelRes)
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CaregiverBottomNavigationBarPreview() {
    MoniMedTheme {
        CaregiverBottomNavigationBar(
            selectedTab = CaregiverTab.HOME,
            onTabSelected = {}
        )
    }
}
